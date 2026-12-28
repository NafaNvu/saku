//! Network diagnostics. Every call is started by the user, bounded in time and sends no user data
//! beyond the host or URL being checked.
#![forbid(unsafe_code)]

use std::io::ErrorKind;
use std::net::{IpAddr, SocketAddr, TcpStream, ToSocketAddrs};
use std::sync::Arc;
use std::time::{Duration, Instant};

use saku_core::{CoreError, Result};
use ureq::tls::{TlsConfig, TlsProvider};

const MAX_ATTEMPTS: u32 = 10;

fn network(detail: impl Into<String>) -> CoreError {
    CoreError::Network {
        detail: detail.into(),
    }
}

fn check_host(host: &str) -> Result<&str> {
    let host = host.trim();
    let allowed = |c: char| c.is_alphanumeric() || matches!(c, '.' | '-' | ':' | '_' | '%');
    if host.is_empty() || host.len() > 253 || !host.chars().all(allowed) {
        return Err(CoreError::Validation { field: "host" });
    }
    Ok(host)
}

fn check_timeout(timeout_ms: u32) -> Result<Duration> {
    if !(100..=30_000).contains(&timeout_ms) {
        return Err(CoreError::Validation { field: "timeout" });
    }
    Ok(Duration::from_millis(timeout_ms.into()))
}

fn lookup(host: &str, port: u16) -> Result<Vec<SocketAddr>> {
    let found: Vec<_> = (check_host(host)?, port)
        .to_socket_addrs()
        .map_err(|_| network("dns"))?
        .collect();
    if found.is_empty() {
        return Err(network("dns"));
    }
    Ok(found)
}

/// Addresses the system resolver returns for a name, without duplicates.
pub fn resolve(host: &str) -> Result<Vec<String>> {
    let mut out: Vec<String> = Vec::new();
    for a in lookup(host, 0)? {
        let ip = a.ip().to_string();
        if !out.contains(&ip) {
            out.push(ip);
        }
    }
    Ok(out)
}

fn is_lan(ip: IpAddr) -> bool {
    match ip.to_canonical() {
        IpAddr::V4(v) => {
            let [a, b, ..] = v.octets();
            v.is_private()
                || v.is_link_local()
                || v.is_multicast()
                || v.is_broadcast()
                || (a == 100 && (64..128).contains(&b))
        }
        IpAddr::V6(v) => v.is_unique_local() || v.is_unicast_link_local() || v.is_multicast(),
    }
}

/// Whether reaching this host touches the local network, which newer Android versions gate
/// behind a permission. Loopback does not count.
pub fn is_local_network(host: &str) -> bool {
    host.trim().trim_end_matches('.').ends_with(".local")
        || lookup(host, 0).is_ok_and(|found| found.iter().any(|a| is_lan(a.ip())))
}

#[derive(Debug, Clone, PartialEq)]
pub struct ProbeReport {
    pub address: String,
    /// One entry per attempt: connect time in ms, or `None` when it failed.
    pub times_ms: Vec<Option<u32>>,
    /// Reason for the last failed attempt.
    pub failure: Option<String>,
}

/// TCP connect check ("ping" without root, and a port check).
pub fn probe(host: &str, port: u16, attempts: u32, timeout_ms: u32) -> Result<ProbeReport> {
    if port == 0 {
        return Err(CoreError::Validation { field: "port" });
    }
    if !(1..=MAX_ATTEMPTS).contains(&attempts) {
        return Err(CoreError::Validation { field: "attempts" });
    }
    let timeout = check_timeout(timeout_ms)?;
    let address = lookup(host, port)?[0];
    let mut failure = None;
    let times_ms = (0..attempts)
        .map(|_| {
            let start = Instant::now();
            match TcpStream::connect_timeout(&address, timeout) {
                Ok(_) => Some(start.elapsed().as_millis() as u32),
                Err(e) => {
                    failure = Some(
                        match e.kind() {
                            ErrorKind::ConnectionRefused => "refused",
                            ErrorKind::TimedOut => "timeout",
                            ErrorKind::PermissionDenied => "permission",
                            _ => "unreachable",
                        }
                        .to_string(),
                    );
                    None
                }
            }
        })
        .collect();
    Ok(ProbeReport {
        address: address.ip().to_string(),
        times_ms,
        failure,
    })
}

#[derive(Debug, Clone, PartialEq)]
pub struct HttpReport {
    pub status: u16,
    pub millis: u32,
    pub server: Option<String>,
    /// Redirect target. Redirects are reported, not followed.
    pub location: Option<String>,
    /// True when the certificate chain and host name were verified.
    pub tls: bool,
}

/// Sends one HEAD request. A bad certificate is an error; there is no way to skip the check.
pub fn http_check(url: &str, timeout_ms: u32) -> Result<HttpReport> {
    let url = url.trim();
    let lower = url.to_ascii_lowercase();
    let tls = lower.starts_with("https://");
    if !(tls || lower.starts_with("http://")) || url.len() > 2048 {
        return Err(CoreError::Validation { field: "url" });
    }
    // Deprecated for lacking post-quantum key exchange. A certificate check sends no secrets, and
    // the alternative (aws-lc) needs CMake to cross-compile.
    #[allow(deprecated)]
    let provider = Arc::new(rustls::crypto::ring::default_provider());
    let agent: ureq::Agent = ureq::Agent::config_builder()
        .timeout_global(Some(check_timeout(timeout_ms)?))
        .http_status_as_error(false)
        .max_redirects(0)
        .max_redirects_will_error(false)
        .tls_config(
            TlsConfig::builder()
                .provider(TlsProvider::Rustls)
                .unversioned_rustls_crypto_provider(provider)
                .build(),
        )
        .build()
        .into();
    let start = Instant::now();
    let response = agent.head(url).call().map_err(|e| match e {
        ureq::Error::BadUri(_) => CoreError::Validation { field: "url" },
        ureq::Error::HostNotFound => network("dns"),
        ureq::Error::Timeout(_) => network("timeout"),
        ureq::Error::Rustls(_) | ureq::Error::Tls(_) => network("tls"),
        // rustls reports certificate problems through the I/O layer.
        ureq::Error::Io(e) if e.kind() == ErrorKind::InvalidData => network("tls"),
        ureq::Error::Io(e) => network(format!("{:?}", e.kind())),
        _ => network("protocol"),
    })?;
    let header = |name| {
        response
            .headers()
            .get(name)
            .and_then(|v| v.to_str().ok())
            .map(str::to_owned)
    };
    Ok(HttpReport {
        status: response.status().as_u16(),
        millis: start.elapsed().as_millis() as u32,
        server: header("server"),
        location: header("location"),
        tls,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::{Read, Write};
    use std::net::TcpListener;

    #[test]
    fn probe_open_and_closed_ports() {
        let listener = TcpListener::bind("127.0.0.1:0").unwrap();
        let port = listener.local_addr().unwrap().port();
        let open = probe("127.0.0.1", port, 3, 1000).unwrap();
        assert!(open.times_ms.iter().all(Option::is_some));
        drop(listener);
        let closed = probe("127.0.0.1", port, 1, 1000).unwrap();
        assert_eq!(closed.times_ms, vec![None]);
        assert_eq!(closed.failure.as_deref(), Some("refused"));
    }

    #[test]
    fn http_reports_redirect_without_following() {
        let listener = TcpListener::bind("127.0.0.1:0").unwrap();
        let port = listener.local_addr().unwrap().port();
        let server = std::thread::spawn(move || {
            let (mut socket, _) = listener.accept().unwrap();
            let _ = socket.read(&mut [0; 2048]).unwrap();
            socket
                .write_all(
                    b"HTTP/1.1 301 Moved\r\nLocation: http://example.invalid/\r\n\
                      Server: uji\r\nContent-Length: 0\r\n\r\n",
                )
                .unwrap();
        });
        let r = http_check(&format!("http://127.0.0.1:{port}/"), 5000).unwrap();
        server.join().unwrap();
        assert_eq!((r.status, r.tls), (301, false));
        assert_eq!(r.location.as_deref(), Some("http://example.invalid/"));
        assert_eq!(r.server.as_deref(), Some("uji"));
    }

    #[test]
    fn rejects_bad_input_and_classifies_local_hosts() {
        assert!(resolve("a b").is_err());
        assert!(probe("127.0.0.1", 0, 1, 1000).is_err());
        assert!(probe("127.0.0.1", 1, 11, 1000).is_err());
        assert!(http_check("ftp://x", 1000).is_err());
        assert!(http_check("https://x", 1).is_err());
        assert!(is_local_network("192.168.1.1"));
        assert!(is_local_network("printer.local"));
        assert!(!is_local_network("127.0.0.1"));
        assert!(!is_local_network("8.8.8.8"));
    }
}
