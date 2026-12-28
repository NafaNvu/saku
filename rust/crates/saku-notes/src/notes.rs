use saku_core::{CoreError, Result, now_ms};
use saku_store::rusqlite::{Row, params};
use saku_store::{Db, db_err};

use crate::{MAX_BODY, MAX_TITLE, check_len, expect_one, fts_query, insert_item};

#[derive(Debug, Clone, PartialEq)]
pub struct Note {
    pub id: String,
    pub title: String,
    pub body: String,
    pub pinned: bool,
    pub revision: i64,
    pub updated_at: i64,
}

const SELECT: &str = "SELECT i.id, n.title, n.body_md, i.pinned, i.revision, i.updated_at
     FROM note n JOIN item i ON i.id = n.item_id";

fn map(r: &Row) -> saku_store::rusqlite::Result<Note> {
    Ok(Note {
        id: r.get(0)?,
        title: r.get(1)?,
        body: r.get(2)?,
        pinned: r.get(3)?,
        revision: r.get(4)?,
        updated_at: r.get(5)?,
    })
}

fn validate(title: &str, body: &str) -> Result<()> {
    if title.trim().is_empty() && body.trim().is_empty() {
        return Err(CoreError::Validation { field: "note" });
    }
    check_len(title, MAX_TITLE, "title")?;
    check_len(body, MAX_BODY, "body")
}

pub fn get(db: &Db, id: &str) -> Result<Note> {
    db.conn()
        .query_row(
            &format!("{SELECT} WHERE i.id = ?1 AND i.deleted_at IS NULL"),
            [id],
            map,
        )
        .map_err(db_err)
}

pub fn create(db: &Db, title: &str, body: &str) -> Result<Note> {
    validate(title, body)?;
    let id = {
        let mut c = db.conn();
        let tx = c.transaction().map_err(db_err)?;
        let id = insert_item(&tx, "note")?;
        tx.execute(
            "INSERT INTO note(item_id,title,body_md) VALUES (?1,?2,?3)",
            params![id, title, body],
        )
        .map_err(db_err)?;
        tx.commit().map_err(db_err)?;
        id
    };
    get(db, &id)
}

/// Fails with `Conflict` if the note changed since `expected_revision` was read.
pub fn update(db: &Db, id: &str, expected_revision: i64, title: &str, body: &str) -> Result<Note> {
    validate(title, body)?;
    {
        let mut c = db.conn();
        let tx = c.transaction().map_err(db_err)?;
        let current: i64 = tx
            .query_row(
                "SELECT revision FROM item WHERE id = ?1 AND kind = 'note' AND deleted_at IS NULL",
                [id],
                |r| r.get(0),
            )
            .map_err(db_err)?;
        if current != expected_revision {
            return Err(CoreError::Conflict);
        }
        tx.execute(
            "UPDATE item SET revision = revision + 1, updated_at = ?2 WHERE id = ?1",
            params![id, now_ms()],
        )
        .map_err(db_err)?;
        tx.execute(
            "UPDATE note SET title = ?2, body_md = ?3 WHERE item_id = ?1",
            params![id, title, body],
        )
        .map_err(db_err)?;
        tx.commit().map_err(db_err)?;
    }
    get(db, id)
}

/// Characters of the body returned by [`list`]; [`get`] returns all of it.
const PREVIEW_CHARS: usize = 300;

/// Pinned first, then newest. A blank query lists everything. Bodies are previews.
pub fn list(db: &Db, query: &str, trashed: bool, limit: u32) -> Result<Vec<Note>> {
    let c = db.conn();
    let deleted = if trashed { "IS NOT NULL" } else { "IS NULL" };
    let fts = fts_query(query);
    let filter = if fts.is_some() {
        "AND i.id IN (SELECT item_id FROM search_index WHERE search_index MATCH ?2)"
    } else {
        "AND ?2 IS NULL"
    };
    let preview = SELECT.replace("n.body_md", &format!("substr(n.body_md,1,{PREVIEW_CHARS})"));
    // Filtering on kind lets the `item_list` index provide both the rows and their order.
    let mut q = c
        .prepare(&format!(
            "{preview} WHERE i.kind = 'note' AND i.deleted_at {deleted} {filter}
             ORDER BY i.pinned DESC, i.updated_at DESC, i.id LIMIT ?1"
        ))
        .map_err(db_err)?;
    let rows = q.query_map(params![limit, fts], map).map_err(db_err)?;
    rows.collect::<saku_store::rusqlite::Result<_>>()
        .map_err(db_err)
}

pub fn set_pinned(db: &Db, id: &str, pinned: bool) -> Result<()> {
    let n = db
        .conn()
        .execute(
            "UPDATE item SET pinned = ?2 WHERE id = ?1",
            params![id, pinned],
        )
        .map_err(db_err)?;
    expect_one(n)
}

/// Trash is reversible; `restore` brings the note back.
pub fn set_trashed(db: &Db, id: &str, trashed: bool) -> Result<()> {
    let n = db
        .conn()
        .execute(
            "UPDATE item SET deleted_at = ?2 WHERE id = ?1 AND kind = 'note'",
            params![id, trashed.then(now_ms)],
        )
        .map_err(db_err)?;
    expect_one(n)
}

pub fn delete_forever(db: &Db, id: &str) -> Result<()> {
    let n = db
        .conn()
        .execute(
            "DELETE FROM item WHERE id = ?1 AND kind = 'note' AND deleted_at IS NOT NULL",
            [id],
        )
        .map_err(db_err)?;
    expect_one(n)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_db;

    #[test]
    fn create_search_update_conflict() {
        let db = test_db();
        let n = create(&db, "Belanja", "kopi susu").unwrap();
        create(&db, "Lain", "teh").unwrap();
        assert_eq!(list(&db, "kop", false, 10).unwrap().len(), 1);
        assert_eq!(list(&db, "", false, 10).unwrap().len(), 2);
        let u = update(&db, &n.id, n.revision, "Belanja", "gula").unwrap();
        assert_eq!(u.revision, n.revision + 1);
        assert_eq!(
            update(&db, &n.id, n.revision, "x", "y"),
            Err(CoreError::Conflict)
        );
        assert!(list(&db, "kopi", false, 10).unwrap().is_empty());
    }

    #[test]
    fn hostile_query_is_not_fts_syntax() {
        let db = test_db();
        create(&db, "a", "b").unwrap();
        for q in ["\"", "a OR", "NEAR(", "*", "col:x", "-a"] {
            list(&db, q, false, 10).unwrap();
        }
    }

    #[test]
    fn list_returns_previews_and_get_the_whole_body() {
        let db = test_db();
        let body = "a".repeat(5_000);
        let n = create(&db, "panjang", &body).unwrap();
        assert_eq!(
            list(&db, "", false, 10).unwrap()[0].body.len(),
            PREVIEW_CHARS
        );
        assert_eq!(get(&db, &n.id).unwrap().body, body);
    }

    /// Run with `cargo test --release -p saku-notes -- --ignored --nocapture`.
    #[test]
    #[ignore = "timing, not a correctness check"]
    fn timing_with_five_thousand_notes() {
        let db = test_db();
        let filler = "kata lain di dalam catatan ".repeat(80);
        let start = std::time::Instant::now();
        for i in 0..5_000 {
            create(&db, &format!("Catatan {i}"), &filler).unwrap();
        }
        println!("insert 5000: {:?}", start.elapsed());
        for (name, query) in [
            ("list 200", ""),
            ("search rare", "4999"),
            ("search common", "kata"),
        ] {
            let start = std::time::Instant::now();
            for _ in 0..20 {
                list(&db, query, false, 200).unwrap();
            }
            println!("{name}: {:?} per call", start.elapsed() / 20);
        }
    }

    #[test]
    fn trash_restore_delete() {
        let db = test_db();
        let n = create(&db, "a", "").unwrap();
        assert!(delete_forever(&db, &n.id).is_err(), "must be trashed first");
        set_trashed(&db, &n.id, true).unwrap();
        assert!(list(&db, "", false, 10).unwrap().is_empty());
        assert_eq!(list(&db, "", true, 10).unwrap().len(), 1);
        set_trashed(&db, &n.id, false).unwrap();
        set_trashed(&db, &n.id, true).unwrap();
        delete_forever(&db, &n.id).unwrap();
        assert!(list(&db, "", true, 10).unwrap().is_empty());
    }
}
