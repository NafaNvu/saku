//! Platform-independent SAKU types. This crate knows nothing about Kotlin or Android.
#![forbid(unsafe_code)]

use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

#[derive(Debug, thiserror::Error, PartialEq, Eq)]
pub enum CoreError {
    #[error("invalid value for {field}")]
    Validation { field: &'static str },
    #[error("not found")]
    NotFound,
    #[error("changed elsewhere")]
    Conflict,
    #[error("storage error {detail}")]
    Storage { detail: String },
    #[error("i/o error {detail}")]
    Io { detail: String },
    #[error("limit exceeded: {limit}")]
    LimitExceeded { limit: &'static str },
    #[error("network error {detail}")]
    Network { detail: String },
    #[error("cancelled")]
    Cancelled,
}

impl From<std::io::Error> for CoreError {
    fn from(e: std::io::Error) -> Self {
        // Only the kind is kept: messages can contain user file names.
        Self::Io {
            detail: format!("{:?}", e.kind()),
        }
    }
}

pub type Result<T> = std::result::Result<T, CoreError>;

/// UTC epoch milliseconds.
pub fn now_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map_or(0, |d| d.as_millis() as i64)
}

/// Directories the app is allowed to write to. Both are supplied by Android.
#[derive(Debug)]
pub struct Dirs {
    pub data: PathBuf,
    pub cache: PathBuf,
}

impl Dirs {
    /// Rejects relative or missing paths before anything is written to them.
    pub fn new(data: &str, cache: &str) -> Result<Self> {
        Ok(Self {
            data: existing_dir(data, "data_dir")?,
            cache: existing_dir(cache, "cache_dir")?,
        })
    }
}

fn existing_dir(value: &str, field: &'static str) -> Result<PathBuf> {
    let path = Path::new(value);
    if path.is_absolute() && path.is_dir() {
        Ok(path.to_path_buf())
    } else {
        Err(CoreError::Validation { field })
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn tmp() -> String {
        std::env::temp_dir().to_string_lossy().into_owned()
    }

    #[test]
    fn accepts_existing_absolute_dirs() {
        assert!(Dirs::new(&tmp(), &tmp()).is_ok());
    }

    #[test]
    fn rejects_relative_path() {
        let err = Dirs::new(".", &tmp()).unwrap_err();
        assert_eq!(err, CoreError::Validation { field: "data_dir" });
    }

    #[test]
    fn rejects_missing_dir() {
        let err = Dirs::new(&tmp(), "/no/such/saku/dir").unwrap_err();
        assert_eq!(err, CoreError::Validation { field: "cache_dir" });
    }
}
