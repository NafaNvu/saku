//! Owns the SQLite connection and schema migrations. Kotlin never opens the file.
#![forbid(unsafe_code)]

pub mod dashboard;

use std::path::Path;
use std::sync::{Mutex, MutexGuard};

pub use rusqlite;
use rusqlite::Connection;
use saku_core::{CoreError, Result};

const MIGRATIONS: &[&str] = &[include_str!("../migrations/001_init.sql")];

pub fn db_err(e: rusqlite::Error) -> CoreError {
    match e {
        rusqlite::Error::QueryReturnedNoRows => CoreError::NotFound,
        // Only the SQLite result code: messages can quote user data.
        rusqlite::Error::SqliteFailure(f, _) => CoreError::Storage {
            detail: format!("{:?}", f.code),
        },
        _ => CoreError::Storage {
            detail: "query".into(),
        },
    }
}

pub fn new_id() -> String {
    uuid::Uuid::now_v7().to_string()
}

pub struct Db(Mutex<Connection>);

impl Db {
    pub fn open(path: &Path) -> Result<Self> {
        let mut conn = Connection::open(path).map_err(db_err)?;
        conn.pragma_update(None, "journal_mode", "WAL")
            .map_err(db_err)?;
        conn.pragma_update(None, "foreign_keys", true)
            .map_err(db_err)?;
        // Deleted text (including expired sensitive captures) is overwritten, not just unlinked.
        conn.pragma_update(None, "secure_delete", true)
            .map_err(db_err)?;
        migrate(&mut conn)?;
        Ok(Self(Mutex::new(conn)))
    }

    pub fn conn(&self) -> MutexGuard<'_, Connection> {
        // Transactions roll back on unwind, so a poisoned lock is still usable.
        self.0.lock().unwrap_or_else(|e| e.into_inner())
    }

    pub fn schema_version(&self) -> Result<u32> {
        self.conn()
            .query_row("PRAGMA user_version", [], |r| r.get(0))
            .map_err(db_err)
    }
}

fn migrate(conn: &mut Connection) -> Result<()> {
    let current: u32 = conn
        .query_row("PRAGMA user_version", [], |r| r.get(0))
        .map_err(db_err)?;
    let current = current as usize;
    if current > MIGRATIONS.len() {
        // A newer app wrote this file; refuse rather than damage it.
        return Err(CoreError::Storage {
            detail: "newer schema".into(),
        });
    }
    for (index, sql) in MIGRATIONS.iter().enumerate().skip(current) {
        let tx = conn.transaction().map_err(db_err)?;
        tx.execute_batch(sql).map_err(db_err)?;
        tx.pragma_update(None, "user_version", index as u32 + 1)
            .map_err(db_err)?;
        tx.commit().map_err(db_err)?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn temp_db() -> std::path::PathBuf {
        std::env::temp_dir().join(format!("saku-{}.db", new_id()))
    }

    #[test]
    fn migrates_once_and_reopens() {
        let path = temp_db();
        assert_eq!(Db::open(&path).unwrap().schema_version().unwrap(), 1);
        assert_eq!(Db::open(&path).unwrap().schema_version().unwrap(), 1);
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn refuses_newer_schema() {
        let path = temp_db();
        Connection::open(&path)
            .unwrap()
            .pragma_update(None, "user_version", 99)
            .unwrap();
        assert!(Db::open(&path).is_err());
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn search_index_follows_rows_and_cascade_works() {
        let path = temp_db();
        let db = Db::open(&path).unwrap();
        let c = db.conn();
        c.execute_batch(
            "INSERT INTO item(id,kind,created_at,updated_at) VALUES ('a','note',0,0);
             INSERT INTO note(item_id,title,body_md) VALUES ('a','Belanja','kopi susu');",
        )
        .unwrap();
        let hits = |q: &str| -> i64 {
            c.query_row(
                "SELECT count(*) FROM search_index WHERE search_index MATCH ?1",
                [q],
                |r| r.get(0),
            )
            .unwrap()
        };
        assert_eq!(hits("kopi"), 1);
        c.execute("UPDATE note SET body_md='teh' WHERE item_id='a'", [])
            .unwrap();
        assert_eq!((hits("kopi"), hits("teh")), (0, 1));
        c.execute("DELETE FROM item WHERE id='a'", []).unwrap();
        assert_eq!(hits("teh"), 0);
        drop(c);
        std::fs::remove_file(path).unwrap();
    }
}
