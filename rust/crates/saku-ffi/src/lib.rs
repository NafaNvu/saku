//! The only crate that knows about Kotlin. Keep logic in the domain crates.

use std::sync::Arc;

use saku_core::{CoreError, Dirs};

uniffi::setup_scaffolding!("saku");

#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum SakuError {
    #[error("invalid value for {field}")]
    Validation { field: String },
}

impl From<CoreError> for SakuError {
    fn from(e: CoreError) -> Self {
        match e {
            CoreError::Validation { field } => Self::Validation {
                field: field.to_owned(),
            },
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
}

#[derive(uniffi::Object)]
pub struct SakuCore {
    _dirs: Dirs,
}

#[uniffi::export]
impl SakuCore {
    #[uniffi::constructor]
    pub fn open(config: CoreConfig) -> Result<Arc<Self>, SakuError> {
        let dirs = Dirs::new(&config.data_dir, &config.cache_dir)?;
        Ok(Arc::new(Self { _dirs: dirs }))
    }

    pub fn info(&self) -> CoreInfo {
        CoreInfo {
            version: env!("CARGO_PKG_VERSION").to_owned(),
            arch: std::env::consts::ARCH.to_owned(),
        }
    }
}

#[cfg(feature = "test-hooks")]
#[uniffi::export]
pub fn test_panic() {
    panic!("deliberate test panic");
}
