//! File operations on descriptors opened by Android.
//!
//! Every descriptor passed in is detached on the Kotlin side and owned by Rust from then on:
//! it is closed here, on success and on error alike.

use std::fs::File;
use std::io::BufReader;
use std::os::fd::{FromRawFd, OwnedFd};
use std::sync::Arc;

use saku_core::CoreError;

use crate::SakuError;

type Res<T> = Result<T, SakuError>;

fn own(fd: i32) -> Res<File> {
    if fd < 0 {
        return Err(CoreError::Validation { field: "fd" }.into());
    }
    // SAFETY: the caller detached this descriptor, so nothing else will close or reuse it.
    Ok(File::from(unsafe { OwnedFd::from_raw_fd(fd) }))
}

#[derive(uniffi::Object, Default)]
pub struct FileJob(saku_files::Job);

#[uniffi::export]
impl FileJob {
    #[uniffi::constructor]
    pub fn new() -> Arc<Self> {
        Arc::default()
    }
    pub fn cancel(&self) {
        self.0.cancel();
    }
    pub fn bytes_done(&self) -> u64 {
        self.0.bytes_done()
    }
}

#[derive(uniffi::Record)]
pub struct NamedFd {
    pub name: String,
    pub fd: i32,
}

/// Implemented in Kotlin: creates a destination file and returns its detached descriptor,
/// or a negative number on failure.
#[uniffi::export(callback_interface)]
pub trait OutputSink: Send + Sync {
    fn create(&self, path: String) -> i32;
}

#[uniffi::export]
pub fn file_sha256(input_fd: i32, job: Arc<FileJob>) -> Res<String> {
    Ok(saku_files::sha256(own(input_fd)?, &job.0)?)
}

#[uniffi::export]
pub fn file_zip(inputs: Vec<NamedFd>, output_fd: i32, job: Arc<FileJob>) -> Res<u32> {
    // Take ownership of every descriptor first so none leaks if one is invalid.
    let opened: Vec<_> = inputs.into_iter().map(|i| (i.name, own(i.fd))).collect();
    let output = own(output_fd);
    let mut files = Vec::new();
    for (name, file) in opened {
        files.push((name, file?));
    }
    Ok(saku_files::zip(files, output?, &job.0)?)
}

#[uniffi::export]
pub fn file_unzip(archive_fd: i32, sink: Box<dyn OutputSink>, job: Arc<FileJob>) -> Res<u32> {
    let archive = BufReader::new(own(archive_fd)?);
    let count = saku_files::unzip(archive, saku_files::Limits::default(), &job.0, |path| {
        let fd = sink.create(path.to_owned());
        own(fd).map_err(|_| CoreError::Io {
            detail: "create output".into(),
        })
    })?;
    Ok(count)
}

#[uniffi::export]
pub fn file_encrypt(
    input_fd: i32,
    output_fd: i32,
    passphrase: String,
    job: Arc<FileJob>,
) -> Res<()> {
    let (input, output) = (own(input_fd), own(output_fd));
    Ok(saku_files::encrypt(input?, output?, &passphrase, &job.0)?)
}

#[uniffi::export]
pub fn file_decrypt(
    input_fd: i32,
    output_fd: i32,
    passphrase: String,
    job: Arc<FileJob>,
) -> Res<()> {
    let (input, output) = (own(input_fd), own(output_fd));
    Ok(saku_files::decrypt(input?, output?, &passphrase, &job.0)?)
}
