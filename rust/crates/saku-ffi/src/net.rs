//! Network diagnostics. These block, so Kotlin calls them off the main thread.

use saku_net::{HttpReport, ProbeReport};

use crate::SakuError;

type Res<T> = Result<T, SakuError>;

#[uniffi::remote(Record)]
pub struct ProbeReport {
    pub address: String,
    pub times_ms: Vec<Option<u32>>,
    pub failure: Option<String>,
}

#[uniffi::remote(Record)]
pub struct HttpReport {
    pub status: u16,
    pub millis: u32,
    pub server: Option<String>,
    pub location: Option<String>,
    pub tls: bool,
}

#[uniffi::export]
pub fn net_resolve(host: String) -> Res<Vec<String>> {
    Ok(saku_net::resolve(&host)?)
}

#[uniffi::export]
pub fn net_is_local(host: String) -> bool {
    saku_net::is_local_network(&host)
}

#[uniffi::export]
pub fn net_probe(host: String, port: u16, attempts: u32, timeout_ms: u32) -> Res<ProbeReport> {
    Ok(saku_net::probe(&host, port, attempts, timeout_ms)?)
}

#[uniffi::export]
pub fn net_http_check(url: String, timeout_ms: u32) -> Res<HttpReport> {
    Ok(saku_net::http_check(&url, timeout_ms)?)
}
