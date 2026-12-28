//! Order and visibility of dashboard tiles. The app owns the set of tiles; only the user's
//! arrangement is stored.

use std::collections::HashSet;

use saku_core::{CoreError, Result};

use crate::{Db, db_err};

const MAX_TILES: usize = 64;

#[derive(Debug, Clone, PartialEq)]
pub struct Tile {
    pub id: String,
    pub visible: bool,
}

/// The saved arrangement applied to `known` (the tiles this app version has). Stored tiles that no
/// longer exist are skipped; new ones are appended, visible.
pub fn layout(db: &Db, known: &[String]) -> Result<Vec<Tile>> {
    let conn = db.conn();
    let mut statement = conn
        .prepare("SELECT tile, visible FROM dashboard_tile ORDER BY position")
        .map_err(db_err)?;
    let saved = statement
        .query_map([], |r| {
            Ok(Tile {
                id: r.get(0)?,
                visible: r.get(1)?,
            })
        })
        .map_err(db_err)?
        .collect::<std::result::Result<Vec<_>, _>>()
        .map_err(db_err)?;

    let mut left: Vec<&String> = known.iter().collect();
    let mut out = Vec::with_capacity(known.len());
    for tile in saved {
        if let Some(index) = left.iter().position(|k| **k == tile.id) {
            left.remove(index);
            out.push(tile);
        }
    }
    out.extend(left.into_iter().map(|id| Tile {
        id: id.clone(),
        visible: true,
    }));
    Ok(out)
}

/// Replaces the saved arrangement. An empty list restores the default.
pub fn save(db: &Db, tiles: &[Tile]) -> Result<()> {
    let mut seen = HashSet::new();
    let valid = tiles.len() <= MAX_TILES
        && tiles
            .iter()
            .all(|t| !t.id.is_empty() && t.id.len() <= 32 && seen.insert(&t.id));
    if !valid {
        return Err(CoreError::Validation { field: "tiles" });
    }
    let mut conn = db.conn();
    let tx = conn.transaction().map_err(db_err)?;
    tx.execute("DELETE FROM dashboard_tile", [])
        .map_err(db_err)?;
    for (position, tile) in tiles.iter().enumerate() {
        tx.execute(
            "INSERT INTO dashboard_tile(tile, position, visible) VALUES (?1, ?2, ?3)",
            (&tile.id, position as i64, tile.visible),
        )
        .map_err(db_err)?;
    }
    tx.commit().map_err(db_err)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn tile(id: &str, visible: bool) -> Tile {
        Tile {
            id: id.into(),
            visible,
        }
    }

    #[test]
    fn saved_order_survives_and_merges_with_known_tiles() {
        let path = std::env::temp_dir().join(format!("saku-{}.db", crate::new_id()));
        let known = |ids: &[&str]| ids.iter().map(|s| s.to_string()).collect::<Vec<_>>();
        let db = Db::open(&path).unwrap();
        assert_eq!(
            layout(&db, &known(&["a", "b"])).unwrap(),
            [tile("a", true), tile("b", true)]
        );
        save(
            &db,
            &[tile("b", false), tile("gone", true), tile("a", true)],
        )
        .unwrap();
        drop(db);
        let db = Db::open(&path).unwrap();
        assert_eq!(
            layout(&db, &known(&["a", "b", "new"])).unwrap(),
            [tile("b", false), tile("a", true), tile("new", true)]
        );
        assert!(save(&db, &[tile("a", true), tile("a", true)]).is_err());
        save(&db, &[]).unwrap();
        assert_eq!(layout(&db, &known(&["a"])).unwrap(), [tile("a", true)]);
        std::fs::remove_file(path).unwrap();
    }
}
