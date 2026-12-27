//! Platform-independent SAKU logic. This crate knows nothing about Kotlin or Android.
#![forbid(unsafe_code)]

use std::path::{Path, PathBuf};

#[derive(Debug, thiserror::Error, PartialEq, Eq)]
pub enum CoreError {
    #[error("invalid value for {field}")]
    Validation { field: &'static str },
}

/// Directories the app is allowed to write to. Both are supplied by Android.
#[derive(Debug)]
pub struct Dirs {
    pub data: PathBuf,
    pub cache: PathBuf,
}

impl Dirs {
    /// Rejects relative or missing paths before anything is written to them.
    pub fn new(data: &str, cache: &str) -> Result<Self, CoreError> {
        Ok(Self {
            data: existing_dir(data, "data_dir")?,
            cache: existing_dir(cache, "cache_dir")?,
        })
    }
}

fn existing_dir(value: &str, field: &'static str) -> Result<PathBuf, CoreError> {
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
