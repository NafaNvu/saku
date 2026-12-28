use rxing::qrcode::QRCodeWriter;
use rxing::{BarcodeFormat, EncodeHintValue, EncodeHints, Writer};
use saku_core::{CoreError, Result};

/// Above this a QR code gets too dense to scan from a phone screen.
pub const MAX_PAYLOAD_BYTES: usize = 1500;
/// Largest camera or image frame accepted.
const MAX_PIXELS: u64 = 4096 * 4096;

/// Square module grid, row by row, `true` = dark. Includes the quiet zone.
#[derive(Debug, Clone, PartialEq)]
pub struct Matrix {
    pub size: u32,
    pub dark: Vec<bool>,
}

pub fn encode(payload: &str) -> Result<Matrix> {
    if payload.is_empty() || payload.len() > MAX_PAYLOAD_BYTES {
        return Err(CoreError::Validation { field: "payload" });
    }
    let hints = EncodeHints::default()
        .with(EncodeHintValue::CharacterSet("UTF-8".into()))
        .with(EncodeHintValue::Margin("4".into()));
    // Asking for 0x0 yields one pixel per module.
    let bits = QRCodeWriter
        .encode_with_hints(payload, &BarcodeFormat::QR_CODE, 0, 0, &hints)
        .map_err(|_| CoreError::Validation { field: "payload" })?;
    let size = bits.width();
    let dark = (0..size)
        .flat_map(|y| (0..size).map(move |x| (x, y)))
        .map(|(x, y)| bits.get(x, y))
        .collect();
    Ok(Matrix { size, dark })
}

/// `luma` is an 8-bit grayscale frame; `stride` is the number of bytes per row.
/// Returns `None` when no code is found. Rotation does not matter for QR.
pub fn decode(luma: &[u8], width: u32, height: u32, stride: u32) -> Result<Option<String>> {
    let bad = CoreError::Validation { field: "frame" };
    if width == 0 || height == 0 || stride < width {
        return Err(bad);
    }
    if u64::from(width) * u64::from(height) > MAX_PIXELS {
        return Err(bad);
    }
    // A hostile stride must not overflow `usize` on 32-bit phones.
    let needed = (height as usize - 1)
        .checked_mul(stride as usize)
        .and_then(|n| n.checked_add(width as usize));
    if needed.is_none_or(|n| luma.len() < n) {
        return Err(bad);
    }
    let mut tight = Vec::with_capacity(width as usize * height as usize);
    for row in luma.chunks(stride as usize).take(height as usize) {
        tight.extend_from_slice(&row[..width as usize]);
    }
    Ok(
        rxing::helpers::detect_in_luma(tight, width, height, Some(BarcodeFormat::QR_CODE))
            .ok()
            .map(|r| r.getText().to_owned()),
    )
}

#[cfg(test)]
mod tests {
    use super::*;

    /// Renders a matrix as a grayscale image with `scale` pixels per module and row padding.
    fn render(m: &Matrix, scale: u32, padding: u32) -> (Vec<u8>, u32, u32) {
        let side = m.size * scale;
        let stride = side + padding;
        let mut luma = vec![255u8; (stride * side) as usize];
        for y in 0..side {
            for x in 0..side {
                if m.dark[(y / scale * m.size + x / scale) as usize] {
                    luma[(y * stride + x) as usize] = 0;
                }
            }
        }
        (luma, side, stride)
    }

    #[test]
    fn round_trip_with_unicode_and_stride() {
        let text = "https://example.com/?q=kopi ☕";
        let (luma, side, stride) = render(&encode(text).unwrap(), 6, 13);
        assert_eq!(
            decode(&luma, side, side, stride).unwrap().as_deref(),
            Some(text)
        );
    }

    #[test]
    fn blank_frame_has_no_code_and_bad_sizes_are_rejected() {
        assert_eq!(decode(&[255; 10_000], 100, 100, 100).unwrap(), None);
        assert!(decode(&[0; 10], 100, 100, 100).is_err());
        assert!(decode(&[0; 100], 10, 10, 5).is_err());
        assert!(decode(&[0; 100], 10, 4096, u32::MAX).is_err());
        assert!(encode("").is_err());
        assert!(encode(&"a".repeat(MAX_PAYLOAD_BYTES + 1)).is_err());
    }
}
