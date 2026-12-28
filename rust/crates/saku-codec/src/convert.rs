use base64::Engine;
use base64::engine::general_purpose::STANDARD;
use saku_core::{CoreError, Result};

/// (category, unit, factor to the category's base unit)
const UNITS: &[(&str, &str, f64)] = &[
    ("Panjang", "mm", 0.001),
    ("Panjang", "cm", 0.01),
    ("Panjang", "m", 1.0),
    ("Panjang", "km", 1000.0),
    ("Panjang", "inci", 0.0254),
    ("Panjang", "kaki", 0.3048),
    ("Panjang", "mil", 1609.344),
    ("Massa", "g", 0.001),
    ("Massa", "kg", 1.0),
    ("Massa", "ton", 1000.0),
    ("Massa", "ons (100 g)", 0.1),
    ("Massa", "pon (lb)", 0.453_592_37),
    ("Data", "B", 1.0),
    ("Data", "KB", 1e3),
    ("Data", "MB", 1e6),
    ("Data", "GB", 1e9),
    ("Data", "KiB", 1024.0),
    ("Data", "MiB", 1_048_576.0),
    ("Data", "GiB", 1_073_741_824.0),
    ("Suhu", "°C", 0.0),
    ("Suhu", "°F", 0.0),
    ("Suhu", "K", 0.0),
];

#[derive(Debug, Clone, PartialEq)]
pub struct MeasureUnit {
    pub category: String,
    pub name: String,
}

pub fn units() -> Vec<MeasureUnit> {
    UNITS
        .iter()
        .map(|(c, n, _)| MeasureUnit {
            category: (*c).into(),
            name: (*n).into(),
        })
        .collect()
}

pub fn convert(value: f64, from: &str, to: &str) -> Result<f64> {
    let find = |name: &str| {
        UNITS
            .iter()
            .find(|u| u.1 == name)
            .ok_or(CoreError::Validation { field: "unit" })
    };
    let (a, b) = (find(from)?, find(to)?);
    if a.0 != b.0 || !value.is_finite() {
        return Err(CoreError::Validation { field: "value" });
    }
    if a.0 != "Suhu" {
        return Ok(value * a.2 / b.2);
    }
    let kelvin = match from {
        "°C" => value + 273.15,
        "°F" => (value - 32.0) * 5.0 / 9.0 + 273.15,
        _ => value,
    };
    Ok(match to {
        "°C" => kelvin - 273.15,
        "°F" => (kelvin - 273.15) * 9.0 / 5.0 + 32.0,
        _ => kelvin,
    })
}

#[derive(Debug, Clone, PartialEq)]
pub struct Bases {
    pub binary: String,
    pub octal: String,
    pub decimal: String,
    pub hex: String,
}

pub fn number_bases(input: &str, radix: u32) -> Result<Bases> {
    let bad = CoreError::Validation { field: "number" };
    if ![2, 8, 10, 16].contains(&radix) {
        return Err(bad);
    }
    let n = u128::from_str_radix(input.trim(), radix).map_err(|_| bad)?;
    Ok(Bases {
        binary: format!("{n:b}"),
        octal: format!("{n:o}"),
        decimal: n.to_string(),
        hex: format!("{n:X}"),
    })
}

pub fn base64_encode(text: &str) -> String {
    STANDARD.encode(text)
}

pub fn base64_decode(text: &str) -> Result<String> {
    let bad = || CoreError::Validation { field: "base64" };
    let bytes = STANDARD.decode(text.trim()).map_err(|_| bad())?;
    String::from_utf8(bytes).map_err(|_| bad())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn close(a: f64, b: f64) -> bool {
        (a - b).abs() < 1e-9
    }

    #[test]
    fn units_convert() {
        assert!(close(convert(1.0, "km", "m").unwrap(), 1000.0));
        assert!(close(convert(100.0, "°C", "°F").unwrap(), 212.0));
        assert!(close(convert(-40.0, "°F", "°C").unwrap(), -40.0));
        assert!(close(convert(1.0, "KiB", "B").unwrap(), 1024.0));
        assert!(convert(1.0, "km", "kg").is_err());
        assert!(convert(f64::NAN, "m", "km").is_err());
    }

    #[test]
    fn bases_and_base64() {
        assert_eq!(number_bases("ff", 16).unwrap().decimal, "255");
        assert!(number_bases("2", 2).is_err());
        assert_eq!(base64_decode(&base64_encode("halo ☕")).unwrap(), "halo ☕");
        assert!(base64_decode("%%%").is_err());
    }
}
