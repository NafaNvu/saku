//! Streaming file operations. Works on any reader and writer, so Android only has to open files.
#![forbid(unsafe_code)]

use std::io::{Read, Seek, Write};
use std::sync::atomic::{AtomicBool, AtomicU64, Ordering};

use age::secrecy::SecretString;
use saku_core::{CoreError, Result};
use sha2::{Digest, Sha256};
use zip::write::SimpleFileOptions;
use zip::{ZipArchive, ZipWriter};

const BUFFER: usize = 64 * 1024;
pub const MIN_PASSPHRASE: usize = 8;

/// Progress and cancellation shared with the caller while an operation runs.
#[derive(Default)]
pub struct Job {
    done: AtomicU64,
    cancelled: AtomicBool,
}

impl Job {
    pub fn cancel(&self) {
        self.cancelled.store(true, Ordering::Relaxed);
    }
    pub fn bytes_done(&self) -> u64 {
        self.done.load(Ordering::Relaxed)
    }
    fn check(&self) -> Result<()> {
        if self.cancelled.load(Ordering::Relaxed) {
            Err(CoreError::Cancelled)
        } else {
            Ok(())
        }
    }
}

/// Copies with fixed memory use. `limit` is checked against bytes actually produced.
fn pump(mut from: impl Read, mut to: impl Write, job: &Job, limit: u64) -> Result<u64> {
    let mut buffer = vec![0; BUFFER];
    let mut total = 0u64;
    loop {
        job.check()?;
        let n = from.read(&mut buffer)?;
        if n == 0 {
            return Ok(total);
        }
        total += n as u64;
        if total > limit {
            return Err(CoreError::LimitExceeded { limit: "size" });
        }
        to.write_all(&buffer[..n])?;
        job.done.fetch_add(n as u64, Ordering::Relaxed);
    }
}

pub fn sha256(input: impl Read, job: &Job) -> Result<String> {
    let mut hasher = Sha256::new();
    pump(input, &mut hasher, job, u64::MAX)?;
    Ok(hasher
        .finalize()
        .iter()
        .map(|b| format!("{b:02x}"))
        .collect())
}

fn zip_err(e: zip::result::ZipError) -> CoreError {
    match e {
        zip::result::ZipError::Io(e) => e.into(),
        zip::result::ZipError::UnsupportedArchive(_) => CoreError::Validation {
            field: "unsupported archive",
        },
        _ => CoreError::Validation { field: "archive" },
    }
}

/// The destination must be seekable (a normal file); pipes from some providers are not.
pub fn zip<R: Read, W: Write + Seek>(
    inputs: Vec<(String, R)>,
    output: W,
    job: &Job,
) -> Result<u32> {
    if inputs.is_empty() {
        return Err(CoreError::Validation { field: "files" });
    }
    let mut writer = ZipWriter::new(output);
    let options = SimpleFileOptions::default().large_file(true);
    let mut used = std::collections::HashSet::new();
    let mut count = 0;
    for (name, input) in inputs {
        // Only the last path component, made unique.
        let base = name.rsplit(['/', '\\']).next().unwrap_or_default();
        let base = if matches!(base, "" | "." | "..") {
            "file"
        } else {
            base
        };
        let mut entry = base.to_owned();
        let mut n = 2;
        while !used.insert(entry.clone()) {
            entry = format!("{n}-{base}");
            n += 1;
        }
        writer.start_file(entry, options).map_err(zip_err)?;
        pump(input, &mut writer, job, u64::MAX)?;
        count += 1;
    }
    writer.finish().map_err(zip_err)?;
    Ok(count)
}

#[derive(Debug, Clone, Copy)]
pub struct Limits {
    pub entries: usize,
    pub total_bytes: u64,
}

impl Default for Limits {
    fn default() -> Self {
        Self {
            entries: 10_000,
            total_bytes: 2 * 1024 * 1024 * 1024,
        }
    }
}

/// Extracts file entries through `create`, which receives a validated relative path.
/// Unsafe paths and links reject the whole archive before anything is written.
pub fn unzip<R: Read + Seek, W: Write>(
    archive: R,
    limits: Limits,
    job: &Job,
    mut create: impl FnMut(&str) -> Result<W>,
) -> Result<u32> {
    let mut zip = ZipArchive::new(archive).map_err(zip_err)?;
    if zip.len() > limits.entries {
        return Err(CoreError::LimitExceeded { limit: "entries" });
    }
    let mut files = Vec::new();
    for i in 0..zip.len() {
        let entry = zip.by_index_raw(i).map_err(zip_err)?;
        let name = entry.name().map_err(zip_err)?.into_owned();
        let unsafe_path = name.starts_with('/')
            || name.contains('\\')
            || name.contains('\0')
            || name.split('/').any(|part| part == "..");
        let link = entry
            .unix_mode()
            .is_some_and(|m| m & 0o170_000 == 0o120_000);
        if unsafe_path || link {
            return Err(CoreError::Validation {
                field: "unsafe entry in archive",
            });
        }
        if !entry.is_dir() {
            let clean: Vec<&str> = name
                .split('/')
                .filter(|p| !p.is_empty() && *p != ".")
                .collect();
            if !clean.is_empty() {
                files.push((i, clean.join("/")));
            }
        }
    }
    let mut left = limits.total_bytes;
    let count = files.len() as u32;
    for (i, path) in files {
        job.check()?;
        let entry = zip.by_index(i).map_err(zip_err)?;
        left -= pump(entry, create(&path)?, job, left)?;
    }
    Ok(count)
}

fn passphrase(value: &str) -> Result<SecretString> {
    if value.chars().count() < MIN_PASSPHRASE {
        return Err(CoreError::Validation {
            field: "passphrase",
        });
    }
    Ok(SecretString::from(value.to_owned()))
}

/// age format (scrypt + ChaCha20-Poly1305), readable by the standard `age` tool.
pub fn encrypt(input: impl Read, output: impl Write, secret: &str, job: &Job) -> Result<()> {
    let encryptor = age::Encryptor::with_user_passphrase(passphrase(secret)?);
    let mut writer = encryptor.wrap_output(output)?;
    pump(input, &mut writer, job, u64::MAX)?;
    writer.finish()?.flush()?;
    Ok(())
}

/// On error the caller must delete the output: it may hold a partial plaintext.
pub fn decrypt(input: impl Read, output: impl Write, secret: &str, job: &Job) -> Result<()> {
    let wrong = |_| CoreError::Validation {
        field: "passphrase or file",
    };
    let decryptor = age::Decryptor::new(input).map_err(wrong)?;
    let identity = age::scrypt::Identity::new(SecretString::from(secret.to_owned()));
    let reader = decryptor
        .decrypt(std::iter::once(&identity as &dyn age::Identity))
        .map_err(wrong)?;
    let mut output = output;
    pump(reader, &mut output, job, u64::MAX)?;
    output.flush()?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::collections::HashMap;
    use std::io::Cursor;

    fn extract(bytes: &[u8], limits: Limits) -> Result<HashMap<String, Vec<u8>>> {
        struct Out(
            std::rc::Rc<std::cell::RefCell<HashMap<String, Vec<u8>>>>,
            String,
        );
        impl Write for Out {
            fn write(&mut self, b: &[u8]) -> std::io::Result<usize> {
                self.0
                    .borrow_mut()
                    .entry(self.1.clone())
                    .or_default()
                    .extend_from_slice(b);
                Ok(b.len())
            }
            fn flush(&mut self) -> std::io::Result<()> {
                Ok(())
            }
        }
        let files = std::rc::Rc::default();
        unzip(Cursor::new(bytes), limits, &Job::default(), |p| {
            Ok(Out(std::rc::Rc::clone(&files), p.to_owned()))
        })?;
        Ok(files.take())
    }

    #[test]
    fn sha256_known_vector() {
        assert_eq!(
            sha256(&b"abc"[..], &Job::default()).unwrap(),
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );
    }

    #[test]
    fn zip_round_trip_with_duplicate_names() {
        let mut out = Cursor::new(Vec::new());
        let inputs = vec![
            ("a.txt".into(), &b"one"[..]),
            ("x/a.txt".into(), &b"two"[..]),
        ];
        zip(inputs, &mut out, &Job::default()).unwrap();
        let out = out.into_inner();
        let files = extract(&out, Limits::default()).unwrap();
        assert_eq!(files["a.txt"], b"one");
        assert_eq!(files["2-a.txt"], b"two");
    }

    #[test]
    fn rejects_traversal_and_oversize() {
        let mut bytes = Cursor::new(Vec::new());
        let mut w = ZipWriter::new(&mut bytes);
        w.start_file("ok.txt", SimpleFileOptions::default())
            .unwrap();
        w.write_all(&[0; 1000]).unwrap();
        w.start_file("../evil", SimpleFileOptions::default())
            .unwrap();
        w.finish().unwrap();
        assert!(matches!(
            extract(bytes.get_ref(), Limits::default()),
            Err(CoreError::Validation { .. })
        ));

        let mut out = Cursor::new(Vec::new());
        zip(
            vec![("big".into(), &[0u8; 5000][..])],
            &mut out,
            &Job::default(),
        )
        .unwrap();
        let out = out.into_inner();
        let tiny = Limits {
            entries: 10,
            total_bytes: 100,
        };
        assert_eq!(
            extract(&out, tiny),
            Err(CoreError::LimitExceeded { limit: "size" })
        );
    }

    #[test]
    fn rejects_symlinks() {
        let mut bytes = Cursor::new(Vec::new());
        let mut w = ZipWriter::new(&mut bytes);
        w.add_symlink("link", "/etc/passwd", SimpleFileOptions::default())
            .unwrap();
        w.finish().unwrap();
        assert!(matches!(
            extract(bytes.get_ref(), Limits::default()),
            Err(CoreError::Validation { .. })
        ));
    }

    #[test]
    fn encrypt_round_trip_wrong_passphrase_and_tamper() {
        let job = Job::default();
        let mut sealed = Vec::new();
        encrypt(&b"rahasia"[..], &mut sealed, "kata-sandi-panjang", &job).unwrap();
        let mut open = Vec::new();
        decrypt(&sealed[..], &mut open, "kata-sandi-panjang", &job).unwrap();
        assert_eq!(open, b"rahasia");
        assert!(decrypt(&sealed[..], &mut Vec::new(), "salah-sekali", &job).is_err());
        *sealed.last_mut().unwrap() ^= 1;
        assert!(decrypt(&sealed[..], &mut Vec::new(), "kata-sandi-panjang", &job).is_err());
        assert!(encrypt(&b"x"[..], &mut Vec::new(), "short", &job).is_err());
    }

    #[test]
    fn cancel_stops_work() {
        let job = Job::default();
        job.cancel();
        assert_eq!(sha256(&b"abc"[..], &job), Err(CoreError::Cancelled));
    }
}
