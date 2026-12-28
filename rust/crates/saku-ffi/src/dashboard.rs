//! Dashboard arrangement across the boundary.

use saku_store::dashboard;

use crate::{SakuCore, SakuError};

#[uniffi::remote(Record)]
pub struct Tile {
    pub id: String,
    pub visible: bool,
}
use saku_store::dashboard::Tile;

#[uniffi::export]
impl SakuCore {
    pub fn dashboard_layout(&self, known: Vec<String>) -> Result<Vec<Tile>, SakuError> {
        Ok(dashboard::layout(&self.db, &known)?)
    }

    pub fn dashboard_save(&self, tiles: Vec<Tile>) -> Result<(), SakuError> {
        Ok(dashboard::save(&self.db, &tiles)?)
    }
}
