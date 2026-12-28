use saku_core::{CoreError, Result, now_ms};
use saku_store::rusqlite::{OptionalExtension, Row, params};
use saku_store::{Db, db_err};

use crate::{MAX_BODY, check_len, expect_one, insert_item};

/// Sensitive text is kept only this long.
const SENSITIVE_TTL_MS: i64 = 60 * 60 * 1000;

#[derive(Debug, Clone, PartialEq)]
pub struct Capture {
    pub id: String,
    pub content: String,
    pub kind: String,
    pub source: String,
    pub sensitive: bool,
    pub expires_at: Option<i64>,
    pub updated_at: i64,
}

/// Characters of a capture returned by [`list`]; [`get`] returns all of it.
const PREVIEW_CHARS: usize = 500;

/// A cheap guess used only for labelling.
pub fn classify(text: &str) -> &'static str {
    let t = text.trim();
    let single = !t.contains(char::is_whitespace);
    if single && (t.starts_with("http://") || t.starts_with("https://")) {
        return "url";
    }
    if single
        && t.split_once('@').is_some_and(|(user, host)| {
            !user.is_empty() && host.contains('.') && !host.contains('@')
        })
    {
        return "email";
    }
    let digits = t.chars().filter(char::is_ascii_digit).count();
    if (7..=15).contains(&digits) && t.chars().all(|c| c.is_ascii_digit() || " +-()".contains(c)) {
        return "phone";
    }
    "text"
}

const SELECT: &str =
    "SELECT i.id, c.content, c.type, c.source, c.sensitive, c.expires_at, i.updated_at
     FROM capture c JOIN item i ON i.id = c.item_id";

fn map(r: &Row) -> saku_store::rusqlite::Result<Capture> {
    Ok(Capture {
        id: r.get(0)?,
        content: r.get(1)?,
        kind: r.get(2)?,
        source: r.get(3)?,
        sensitive: r.get(4)?,
        expires_at: r.get(5)?,
        updated_at: r.get(6)?,
    })
}

/// Saves text. The same text saved twice moves to the top instead of duplicating.
pub fn add(db: &Db, text: &str, source: &str, sensitive: bool) -> Result<Capture> {
    let content = text.trim();
    if content.is_empty() {
        return Err(CoreError::Validation { field: "text" });
    }
    check_len(content, MAX_BODY, "text")?;
    let mut c = db.conn();
    let tx = c.transaction().map_err(db_err)?;
    let existing: Option<String> = tx
        .query_row(
            "SELECT item_id FROM capture WHERE content = ?1 AND sensitive = ?2",
            params![content, sensitive],
            |r| r.get(0),
        )
        .optional()
        .map_err(db_err)?;
    let now = now_ms();
    let expires = sensitive.then_some(now + SENSITIVE_TTL_MS);
    let id = match existing {
        Some(id) => {
            tx.execute(
                "UPDATE item SET updated_at = ?2 WHERE id = ?1",
                params![id, now],
            )
            .map_err(db_err)?;
            tx.execute(
                "UPDATE capture SET expires_at = ?2 WHERE item_id = ?1",
                params![id, expires],
            )
            .map_err(db_err)?;
            id
        }
        None => {
            let id = insert_item(&tx, "capture")?;
            tx.execute(
                "INSERT INTO capture(item_id,content,type,source,sensitive,expires_at)
                 VALUES (?1,?2,?3,?4,?5,?6)",
                params![id, content, classify(content), source, sensitive, expires],
            )
            .map_err(db_err)?;
            id
        }
    };
    let out = tx
        .query_row(&format!("{SELECT} WHERE i.id = ?1"), [&id], map)
        .map_err(db_err)?;
    tx.commit().map_err(db_err)?;
    Ok(out)
}

pub fn list(db: &Db, limit: u32) -> Result<Vec<Capture>> {
    purge_expired(db, now_ms())?;
    let c = db.conn();
    // Long text is cut so that a full list stays small in memory.
    let preview = SELECT.replace("c.content", &format!("substr(c.content,1,{PREVIEW_CHARS})"));
    let mut q = c
        .prepare(&format!(
            "{preview} WHERE i.kind = 'capture'
             ORDER BY i.pinned DESC, i.updated_at DESC, i.id LIMIT ?1"
        ))
        .map_err(db_err)?;
    let rows = q.query_map([limit], map).map_err(db_err)?;
    rows.collect::<saku_store::rusqlite::Result<_>>()
        .map_err(db_err)
}

pub fn get(db: &Db, id: &str) -> Result<Capture> {
    db.conn()
        .query_row(&format!("{SELECT} WHERE i.id = ?1"), [id], map)
        .map_err(db_err)
}

pub fn purge_expired(db: &Db, now: i64) -> Result<u64> {
    db.conn()
        .execute(
            "DELETE FROM item WHERE id IN
             (SELECT item_id FROM capture WHERE expires_at IS NOT NULL AND expires_at <= ?1)",
            [now],
        )
        .map(|n| n as u64)
        .map_err(db_err)
}

pub fn delete(db: &Db, id: &str) -> Result<()> {
    let n = db
        .conn()
        .execute("DELETE FROM item WHERE id = ?1 AND kind = 'capture'", [id])
        .map_err(db_err)?;
    expect_one(n)
}

/// Moves a capture into a note or a task. The capture is removed.
pub fn promote(db: &Db, id: &str, to_task: bool) -> Result<String> {
    let capture = get(db, id)?;
    // A note or task would keep the text past its expiry and make it searchable.
    if capture.sensitive {
        return Err(CoreError::Validation { field: "sensitive" });
    }
    let content = capture.content;
    let title: String = content
        .lines()
        .next()
        .unwrap_or("")
        .chars()
        .take(80)
        .collect();
    let new_id = if to_task {
        crate::tasks::create(db, &title, &content, None, "none")?.id
    } else {
        crate::notes::create(db, &title, &content)?.id
    };
    delete(db, id)?;
    Ok(new_id)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_db;

    #[test]
    fn classifies() {
        assert_eq!(classify("https://example.com/a"), "url");
        assert_eq!(classify("a@example.com"), "email");
        assert_eq!(classify("+62 812-3456-7890"), "phone");
        assert_eq!(classify("see https://example.com"), "text");
    }

    #[test]
    fn dedupes_and_rejects_blank() {
        let db = test_db();
        let a = add(&db, " halo ", "paste", false).unwrap();
        let b = add(&db, "halo", "share", false).unwrap();
        assert_eq!(a.id, b.id);
        assert_eq!(list(&db, 10).unwrap().len(), 1);
        assert!(add(&db, "  ", "paste", false).is_err());
    }

    #[test]
    fn sensitive_expires_and_is_not_searchable() {
        let db = test_db();
        add(&db, "rahasia", "paste", true).unwrap();
        let hits: i64 = db
            .conn()
            .query_row("SELECT count(*) FROM search_index", [], |r| r.get(0))
            .unwrap();
        assert_eq!(hits, 0);
        assert_eq!(purge_expired(&db, now_ms()).unwrap(), 0);
        assert_eq!(
            purge_expired(&db, now_ms() + SENSITIVE_TTL_MS + 1).unwrap(),
            1
        );
    }

    #[test]
    fn list_is_a_preview_and_sensitive_text_is_not_promoted() {
        let db = test_db();
        let long = "é".repeat(PREVIEW_CHARS * 3);
        let a = add(&db, &long, "paste", false).unwrap();
        assert_eq!(
            list(&db, 10).unwrap()[0].content.chars().count(),
            PREVIEW_CHARS
        );
        assert_eq!(get(&db, &a.id).unwrap().content, long);
        let s = add(&db, "rahasia", "paste", true).unwrap();
        assert!(promote(&db, &s.id, false).is_err());
    }

    #[test]
    fn promotes_to_note() {
        let db = test_db();
        let c = add(&db, "judul\nisi", "paste", false).unwrap();
        let id = promote(&db, &c.id, false).unwrap();
        assert_eq!(crate::notes::get(&db, &id).unwrap().title, "judul");
        assert!(list(&db, 10).unwrap().is_empty());
    }
}
