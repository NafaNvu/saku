use saku_core::{CoreError, Result, now_ms};
use saku_store::rusqlite::{Row, params};
use saku_store::{Db, db_err};

use crate::{MAX_BODY, MAX_TITLE, check_len, expect_one, insert_item};

const DAY_MS: i64 = 86_400_000;

#[derive(Debug, Clone, PartialEq)]
pub struct Task {
    pub id: String,
    pub title: String,
    pub details: String,
    pub done: bool,
    pub due_at: Option<i64>,
    pub repeat: String,
}

const SELECT: &str = "SELECT i.id, t.title, t.details, t.done, t.due_at, t.repeat
     FROM task t JOIN item i ON i.id = t.item_id";

fn map(r: &Row) -> saku_store::rusqlite::Result<Task> {
    Ok(Task {
        id: r.get(0)?,
        title: r.get(1)?,
        details: r.get(2)?,
        done: r.get(3)?,
        due_at: r.get(4)?,
        repeat: r.get(5)?,
    })
}

fn query(db: &Db, clause: &str, args: impl saku_store::rusqlite::Params) -> Result<Vec<Task>> {
    let c = db.conn();
    let mut q = c
        .prepare(&format!("{SELECT} WHERE i.deleted_at IS NULL {clause}"))
        .map_err(db_err)?;
    let rows = q.query_map(args, map).map_err(db_err)?;
    rows.collect::<saku_store::rusqlite::Result<_>>()
        .map_err(db_err)
}

pub fn create(
    db: &Db,
    title: &str,
    details: &str,
    due_at: Option<i64>,
    repeat: &str,
) -> Result<Task> {
    if title.trim().is_empty() {
        return Err(CoreError::Validation { field: "title" });
    }
    check_len(title, MAX_TITLE, "title")?;
    check_len(details, MAX_BODY, "details")?;
    if !["none", "daily", "weekly", "monthly"].contains(&repeat) {
        return Err(CoreError::Validation { field: "repeat" });
    }
    if repeat != "none" && due_at.is_none() {
        return Err(CoreError::Validation { field: "due_at" });
    }
    let mut c = db.conn();
    let tx = c.transaction().map_err(db_err)?;
    let id = insert_item(&tx, "task")?;
    tx.execute(
        "INSERT INTO task(item_id,title,details,due_at,repeat) VALUES (?1,?2,?3,?4,?5)",
        params![id, title, details, due_at, repeat],
    )
    .map_err(db_err)?;
    tx.commit().map_err(db_err)?;
    Ok(Task {
        id,
        title: title.into(),
        details: details.into(),
        done: false,
        due_at,
        repeat: repeat.into(),
    })
}

/// Open tasks first (soonest due first, undated last), then finished ones.
pub fn list(db: &Db, limit: u32) -> Result<Vec<Task>> {
    query(
        db,
        "ORDER BY t.done, t.due_at IS NULL, t.due_at, t.completed_at DESC, i.id LIMIT ?1",
        [limit],
    )
}

/// Open tasks due after `now`, used to schedule reminders.
pub fn upcoming(db: &Db, now: i64, limit: u32) -> Result<Vec<Task>> {
    query(
        db,
        "AND t.done = 0 AND t.due_at > ?1 ORDER BY t.due_at LIMIT ?2",
        params![now, limit],
    )
}

pub fn get(db: &Db, id: &str) -> Result<Task> {
    query(db, "AND i.id = ?1", [id])?
        .pop()
        .ok_or(CoreError::NotFound)
}

/// Marks a task done. A repeating task creates its next occurrence, which is returned.
/// `utc_offset_min` keeps the local wall-clock time and day of month.
pub fn complete(db: &Db, id: &str, utc_offset_min: i32) -> Result<Option<Task>> {
    let task = get(db, id)?;
    if task.done {
        return Ok(None);
    }
    let changed = db
        .conn()
        .execute(
            "UPDATE task SET done = 1, completed_at = ?2 WHERE item_id = ?1 AND done = 0",
            params![id, now_ms()],
        )
        .map_err(db_err)?;
    expect_one(changed)?;
    let Some(due) = task.due_at.filter(|_| task.repeat != "none") else {
        return Ok(None);
    };
    let offset = i64::from(utc_offset_min) * 60_000;
    let next = next_due(due + offset, &task.repeat, now_ms() + offset) - offset;
    create(db, &task.title, &task.details, Some(next), &task.repeat).map(Some)
}

pub fn delete(db: &Db, id: &str) -> Result<()> {
    let n = db
        .conn()
        .execute("DELETE FROM item WHERE id = ?1 AND kind = 'task'", [id])
        .map_err(db_err)?;
    expect_one(n)
}

/// First occurrence after both the old due time and now, in local milliseconds.
fn next_due(due: i64, repeat: &str, now: i64) -> i64 {
    let mut steps = 1;
    loop {
        let next = match repeat {
            "daily" => due + steps * DAY_MS,
            "weekly" => due + steps * 7 * DAY_MS,
            _ => add_months(due, steps),
        };
        if next > now {
            return next;
        }
        steps += 1;
    }
}

/// Adds calendar months, clamping the day (31 Jan + 1 month = end of February).
/// Always counted from the original date so the day does not drift.
fn add_months(ms: i64, months: i64) -> i64 {
    let (y, m, d) = civil_from_days(ms.div_euclid(DAY_MS));
    let total = y * 12 + (m - 1) + months;
    let (ny, nm) = (total.div_euclid(12), total.rem_euclid(12) + 1);
    let next = total + 1;
    let month_len = days_from_civil(next.div_euclid(12), next.rem_euclid(12) + 1, 1)
        - days_from_civil(ny, nm, 1);
    days_from_civil(ny, nm, d.min(month_len)) * DAY_MS + ms.rem_euclid(DAY_MS)
}

// Howard Hinnant's public-domain civil calendar conversions.
fn days_from_civil(y: i64, m: i64, d: i64) -> i64 {
    let y = if m <= 2 { y - 1 } else { y };
    let era = y.div_euclid(400);
    let yoe = y - era * 400;
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1;
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
    era * 146_097 + doe - 719_468
}

fn civil_from_days(z: i64) -> (i64, i64, i64) {
    let z = z + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z - era * 146_097;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    (
        if m <= 2 {
            yoe + era * 400 + 1
        } else {
            yoe + era * 400
        },
        m,
        d,
    )
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::test_db;

    fn day(y: i64, m: i64, d: i64) -> i64 {
        days_from_civil(y, m, d) * DAY_MS
    }

    #[test]
    fn month_end_is_clamped_without_drift() {
        assert_eq!(add_months(day(2027, 1, 31), 1), day(2027, 2, 28));
        assert_eq!(add_months(day(2027, 1, 31), 2), day(2027, 3, 31));
        assert_eq!(add_months(day(2027, 12, 15), 1), day(2028, 1, 15));
        assert_eq!(civil_from_days(days_from_civil(2028, 2, 29)), (2028, 2, 29));
    }

    #[test]
    fn repeating_task_skips_missed_occurrences() {
        let db = test_db();
        let due = now_ms() - 10 * DAY_MS;
        let t = create(&db, "minum obat", "", Some(due), "daily").unwrap();
        let next = complete(&db, &t.id, 420).unwrap().unwrap();
        let next_due = next.due_at.unwrap();
        assert!(next_due > now_ms() && next_due <= now_ms() + DAY_MS);
        assert_eq!((next_due - due) % DAY_MS, 0);
        assert!(
            complete(&db, &t.id, 420).unwrap().is_none(),
            "done only once"
        );
    }

    #[test]
    fn validates_and_orders() {
        let db = test_db();
        assert!(create(&db, " ", "", None, "none").is_err());
        assert!(create(&db, "x", "", None, "daily").is_err());
        create(&db, "nanti", "", None, "none").unwrap();
        create(&db, "besok", "", Some(now_ms() + DAY_MS), "none").unwrap();
        assert_eq!(list(&db, 10).unwrap()[0].title, "besok");
        assert_eq!(upcoming(&db, now_ms(), 10).unwrap().len(), 1);
    }
}
