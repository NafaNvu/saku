//! The only crate that knows about Kotlin. Keep logic in the domain crates.

use std::sync::Arc;

use saku_core::{CoreError, Dirs};
use saku_store::Db;

uniffi::setup_scaffolding!("saku");

mod codec;
mod dashboard;
mod files;
mod net;
mod notes;

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum SakuError {
    #[error("invalid value for {field}")]
    Validation { field: String },
    #[error("not found")]
    NotFound,
    #[error("changed elsewhere")]
    Conflict,
    #[error("storage error {detail}")]
    Storage { detail: String },
    #[error("i/o error {detail}")]
    Io { detail: String },
    #[error("limit exceeded: {limit}")]
    LimitExceeded { limit: String },
    #[error("network error {detail}")]
    Network { detail: String },
    #[error("cancelled")]
    Cancelled,
}

impl From<CoreError> for SakuError {
    fn from(e: CoreError) -> Self {
        match e {
            CoreError::Validation { field } => Self::Validation {
                field: field.to_owned(),
            },
            CoreError::NotFound => Self::NotFound,
            CoreError::Conflict => Self::Conflict,
            CoreError::Storage { detail } => Self::Storage { detail },
            CoreError::Io { detail } => Self::Io { detail },
            CoreError::LimitExceeded { limit } => Self::LimitExceeded {
                limit: limit.to_owned(),
            },
            CoreError::Network { detail } => Self::Network { detail },
            CoreError::Cancelled => Self::Cancelled,
        }
    }
}

#[derive(uniffi::Record)]
pub struct CoreConfig {
    pub data_dir: String,
    pub cache_dir: String,
}

#[derive(uniffi::Record)]
pub struct CoreInfo {
    pub version: String,
    pub arch: String,
    pub schema_version: u32,
}

#[derive(uniffi::Object)]
pub struct SakuCore {
    pub(crate) db: Db,
}

#[uniffi::export]
impl SakuCore {
    #[uniffi::constructor]
    pub fn open(config: CoreConfig) -> Result<Arc<Self>, SakuError> {
        let dirs = Dirs::new(&config.data_dir, &config.cache_dir)?;
        let db = Db::open(&dirs.data.join("saku.db"))?;
        // Expired sensitive captures go as soon as the app starts, not when their screen opens.
        saku_notes::capture::purge_expired(&db, saku_core::now_ms())?;
        Ok(Arc::new(Self { db }))
    }

    pub fn info(&self) -> Result<CoreInfo, SakuError> {
        Ok(CoreInfo {
            version: env!("CARGO_PKG_VERSION").to_owned(),
            arch: std::env::consts::ARCH.to_owned(),
            schema_version: self.db.schema_version()?,
        })
    }
}

#[cfg(feature = "test-hooks")]
#[uniffi::export]
pub fn test_panic() {
    panic!("deliberate test panic");
}
