//! Counts shown on the dashboard.

use saku_core::Result;
use saku_store::{Db, db_err};

#[derive(Debug, Clone, PartialEq)]
pub struct Overview {
    pub notes: u32,
    pub open_tasks: u32,
    /// Open tasks due before the end of the day, overdue ones included.
    pub due_today: u32,
    pub captures: u32,
}

/// `day_end` is the first millisecond of tomorrow in the user's time zone.
pub fn overview(db: &Db, day_end: i64) -> Result<Overview> {
    crate::capture::purge_expired(db, saku_core::now_ms())?;
    db.conn()
        .query_row(
            "SELECT
               (SELECT count(*) FROM item WHERE kind = 'note' AND deleted_at IS NULL),
               (SELECT count(*) FROM task WHERE done = 0),
               (SELECT count(*) FROM task WHERE done = 0 AND due_at < ?1),
               (SELECT count(*) FROM capture)",
            [day_end],
            |r| {
                Ok(Overview {
                    notes: r.get(0)?,
                    open_tasks: r.get(1)?,
                    due_today: r.get(2)?,
                    captures: r.get(3)?,
                })
            },
        )
        .map_err(db_err)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::{notes, tasks, test_db};

    #[test]
    fn counts_only_live_items() {
        let db = test_db();
        let n = notes::create(&db, "a", "").unwrap();
        notes::create(&db, "b", "").unwrap();
        notes::set_trashed(&db, &n.id, true).unwrap();
        tasks::create(&db, "lewat", "", Some(10), "none").unwrap();
        tasks::create(&db, "tanpa", "", None, "none").unwrap();
        let o = overview(&db, 1_000).unwrap();
        assert_eq!(
            (o.notes, o.open_tasks, o.due_today, o.captures),
            (1, 2, 1, 0)
        );
    }
}
