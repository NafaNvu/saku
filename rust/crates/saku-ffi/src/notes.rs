//! Capture, notes and tasks across the boundary.

use saku_notes::{capture, notes, overview, tasks};

#[uniffi::remote(Record)]
pub struct Overview {
    pub notes: u32,
    pub open_tasks: u32,
    pub due_today: u32,
    pub captures: u32,
}
use saku_notes::overview::Overview;

use crate::{SakuCore, SakuError};

type Res<T> = Result<T, SakuError>;

#[uniffi::remote(Record)]
pub struct Capture {
    pub id: String,
    pub content: String,
    pub kind: String,
    pub source: String,
    pub sensitive: bool,
    pub expires_at: Option<i64>,
    pub updated_at: i64,
}
use saku_notes::capture::Capture;

#[uniffi::remote(Record)]
pub struct Note {
    pub id: String,
    pub title: String,
    pub body: String,
    pub pinned: bool,
    pub revision: i64,
    pub updated_at: i64,
}
use saku_notes::notes::Note;

#[uniffi::remote(Record)]
pub struct Task {
    pub id: String,
    pub title: String,
    pub details: String,
    pub done: bool,
    pub due_at: Option<i64>,
    pub repeat: String,
}
use saku_notes::tasks::Task;

#[uniffi::export]
impl SakuCore {
    pub fn overview(&self, day_end: i64) -> Res<Overview> {
        Ok(overview::overview(&self.db, day_end)?)
    }

    pub fn capture_get(&self, id: String) -> Res<Capture> {
        Ok(capture::get(&self.db, &id)?)
    }

    pub fn capture_add(&self, text: String, source: String, sensitive: bool) -> Res<Capture> {
        Ok(capture::add(&self.db, &text, &source, sensitive)?)
    }
    pub fn capture_list(&self, limit: u32) -> Res<Vec<Capture>> {
        Ok(capture::list(&self.db, limit)?)
    }
    pub fn capture_delete(&self, id: String) -> Res<()> {
        Ok(capture::delete(&self.db, &id)?)
    }
    pub fn capture_promote(&self, id: String, to_task: bool) -> Res<String> {
        Ok(capture::promote(&self.db, &id, to_task)?)
    }

    pub fn note_list(&self, query: String, trashed: bool, limit: u32) -> Res<Vec<Note>> {
        Ok(notes::list(&self.db, &query, trashed, limit)?)
    }
    pub fn note_get(&self, id: String) -> Res<Note> {
        Ok(notes::get(&self.db, &id)?)
    }
    pub fn note_create(&self, title: String, body: String) -> Res<Note> {
        Ok(notes::create(&self.db, &title, &body)?)
    }
    pub fn note_update(
        &self,
        id: String,
        expected_revision: i64,
        title: String,
        body: String,
    ) -> Res<Note> {
        Ok(notes::update(
            &self.db,
            &id,
            expected_revision,
            &title,
            &body,
        )?)
    }
    pub fn note_set_pinned(&self, id: String, pinned: bool) -> Res<()> {
        Ok(notes::set_pinned(&self.db, &id, pinned)?)
    }
    pub fn note_set_trashed(&self, id: String, trashed: bool) -> Res<()> {
        Ok(notes::set_trashed(&self.db, &id, trashed)?)
    }
    pub fn note_delete_forever(&self, id: String) -> Res<()> {
        Ok(notes::delete_forever(&self.db, &id)?)
    }

    pub fn task_list(&self, limit: u32) -> Res<Vec<Task>> {
        Ok(tasks::list(&self.db, limit)?)
    }
    pub fn task_upcoming(&self, now: i64, limit: u32) -> Res<Vec<Task>> {
        Ok(tasks::upcoming(&self.db, now, limit)?)
    }
    pub fn task_create(
        &self,
        title: String,
        details: String,
        due_at: Option<i64>,
        repeat: String,
    ) -> Res<Task> {
        Ok(tasks::create(&self.db, &title, &details, due_at, &repeat)?)
    }
    pub fn task_complete(&self, id: String, utc_offset_min: i32) -> Res<Option<Task>> {
        Ok(tasks::complete(&self.db, &id, utc_offset_min)?)
    }
    pub fn task_delete(&self, id: String) -> Res<()> {
        Ok(tasks::delete(&self.db, &id)?)
    }
}
