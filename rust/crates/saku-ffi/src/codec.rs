//! QR and converters. Stateless, so plain functions.

use saku_codec::{convert, qr};

use crate::SakuError;

type Res<T> = Result<T, SakuError>;

#[uniffi::remote(Record)]
pub struct Matrix {
    pub size: u32,
    pub dark: Vec<bool>,
}
use saku_codec::qr::Matrix;

#[uniffi::remote(Record)]
pub struct MeasureUnit {
    pub category: String,
    pub name: String,
}
use saku_codec::convert::MeasureUnit;

#[uniffi::remote(Record)]
pub struct Bases {
    pub binary: String,
    pub octal: String,
    pub decimal: String,
    pub hex: String,
}
use saku_codec::convert::Bases;

#[uniffi::export]
pub fn qr_encode(payload: String) -> Res<Matrix> {
    Ok(qr::encode(&payload)?)
}

#[uniffi::export]
pub fn qr_decode(luma: Vec<u8>, width: u32, height: u32, stride: u32) -> Res<Option<String>> {
    Ok(qr::decode(&luma, width, height, stride)?)
}

#[uniffi::export]
pub fn convert_units() -> Vec<MeasureUnit> {
    convert::units()
}

#[uniffi::export]
pub fn convert_value(value: f64, from: String, to: String) -> Res<f64> {
    Ok(convert::convert(value, &from, &to)?)
}

#[uniffi::export]
pub fn convert_bases(input: String, radix: u32) -> Res<Bases> {
    Ok(convert::number_bases(&input, radix)?)
}

#[uniffi::export]
pub fn text_base64_encode(text: String) -> String {
    convert::base64_encode(&text)
}

#[uniffi::export]
pub fn text_base64_decode(text: String) -> Res<String> {
    Ok(convert::base64_decode(&text)?)
}
