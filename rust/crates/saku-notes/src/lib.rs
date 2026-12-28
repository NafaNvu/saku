//! Quick Capture, notes and tasks.
#![forbid(unsafe_code)]

pub mod capture;
pub mod notes;
pub mod overview;
pub mod tasks;

use saku_core::{CoreError, Result, now_ms};
use saku_store::rusqlite::{Connection, params};
use saku_store::{db_err, new_id};

const MAX_TITLE: usize = 500;
const MAX_BODY: usize = 200_000;

fn check_len(value: &str, max: usize, field: &'static str) -> Result<()> {
    if value.chars().count() > max {
        return Err(CoreError::Validation { field });
    }
    Ok(())
}

fn insert_item(c: &Connection, kind: &str) -> Result<String> {
    let id = new_id();
    let now = now_ms();
    c.execute(
        "INSERT INTO item(id,kind,created_at,updated_at) VALUES (?1,?2,?3,?3)",
        params![id, kind, now],
    )
    .map_err(db_err)?;
    Ok(id)
}

fn expect_one(rows: usize) -> Result<()> {
    if rows == 0 {
        Err(CoreError::NotFound)
    } else {
        Ok(())
    }
}

/// Turns free text into an FTS5 query: every word must match as a prefix.
/// Quoting each word means user input can never be read as FTS syntax.
fn fts_query(text: &str) -> Option<String> {
    let terms: Vec<String> = text
        .split(|c: char| !c.is_alphanumeric())
        .filter(|w| !w.is_empty())
        .map(|w| format!("\"{w}\"*"))
        .collect();
    (!terms.is_empty()).then(|| terms.join(" "))
}

#[cfg(test)]
pub(crate) fn test_db() -> saku_store::Db {
    let path = std::env::temp_dir().join(format!("saku-notes-{}.db", new_id()));
    saku_store::Db::open(&path).unwrap()
}
