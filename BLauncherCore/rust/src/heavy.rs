//! Opt-in heavy-modpack planning. Reduces workload, not missing native support.
const MAX_TEXT: usize = 4 * 1024 * 1024;
const KEYS: [&str; 8] = [
    "renderDistance",
    "simulationDistance",
    "entityDistanceScaling",
    "graphicsMode",
    "renderClouds",
    "particles",
    "biomeBlendRadius",
    "entityShadows",
];

fn validate(text: &str) -> Result<(), &'static str> {
    if text.len() > MAX_TEXT || text.contains('\0') {
        return Err("Invalid or oversized heavy-profile options");
    }
    Ok(())
}
fn value<'a>(text: &'a str, key: &str) -> Option<&'a str> {
    text.lines()
        .filter_map(|line| line.strip_prefix(key)?.strip_prefix(':'))
        .next_back()
}

/// Bound maximum heap by user selection, total RAM, current availability and bitness.
/// Memory snapshots are advisory; native allocations and other apps can still cause OOM.
pub fn heap_plan(
    requested: i32,
    total: i32,
    available: i32,
    is_64_bit: bool,
) -> Result<[i32; 2], &'static str> {
    if requested < 128 || total < 128 || available < 0 || available > total {
        return Err("Invalid heavy-profile memory snapshot or selected heap");
    }
    let reserve = (total / 4).clamp(1024, 2048);
    let maximum = requested
        .min(total.saturating_sub(reserve))
        .min(total / 2)
        .min(available.saturating_sub(512))
        .min(if is_64_bit { 6144 } else { 1024 });
    if maximum < 128 {
        return Err("Not enough currently available RAM for the heavy profile. Close other apps and retry, or disable the profile.");
    }
    Ok([maximum.min(512), maximum])
}

/// The baseline is captured once per game directory. Restore only our eight keys.
/// Existing distances below the preset remain low. FPS/VSync and mod configs are untouched.
pub fn transform_options(
    text: &str,
    baseline: &str,
    enabled: bool,
) -> Result<String, &'static str> {
    validate(text)?;
    validate(baseline)?;
    let mut lines: Vec<String> = text.lines().map(str::to_owned).collect();
    for key in KEYS {
        let prefix = format!("{key}:");
        let original = value(baseline, key);
        let replacement = if enabled {
            match key {
                "renderDistance" | "simulationDistance" => {
                    let cap = if key == "renderDistance" { 6 } else { 4 };
                    let current = original
                        .and_then(|v| v.parse::<i32>().ok())
                        .filter(|v| *v >= 2)
                        .unwrap_or(cap);
                    Some(current.min(cap).to_string())
                }
                "entityDistanceScaling" => {
                    let current = original
                        .and_then(|v| v.parse::<f64>().ok())
                        .filter(|v| v.is_finite() && *v > 0.0)
                        .unwrap_or(0.5);
                    Some(current.min(0.5).to_string())
                }
                "renderClouds" | "entityShadows" => Some("false".into()),
                "particles" => Some("2".into()),
                _ => Some("0".into()),
            }
        } else {
            original.map(str::to_owned)
        };
        lines.retain(|line| !line.starts_with(&prefix));
        if let Some(v) = replacement {
            lines.push(format!("{prefix}{v}"));
        }
    }
    Ok(lines.join("\n") + "\n")
}

#[cfg(test)]
mod tests {
    use super::*;
    #[test]
    fn heap_respects_user_available_total_and_bitness() {
        assert_eq!(heap_plan(4096, 8192, 6000, true), Ok([512, 4096]));
        assert_eq!(heap_plan(4096, 8192, 2000, true), Ok([512, 1488]));
        assert_eq!(heap_plan(8192, 4096, 3500, true), Ok([512, 2048]));
        assert_eq!(heap_plan(8192, 16384, 14000, true), Ok([512, 6144]));
        assert_eq!(heap_plan(4096, 8192, 6000, false), Ok([512, 1024]));
        assert_eq!(heap_plan(256, 8192, 6000, true), Ok([256, 256]));
        assert!(heap_plan(4096, 8192, 600, true).is_err());
        assert!(heap_plan(-1, 8192, 6000, true).is_err());
        assert!(heap_plan(4096, 8192, 9000, true).is_err());
        assert!(heap_plan(i32::MAX, i32::MAX, i32::MAX, true).is_ok());
    }
    #[test]
    fn only_owned_keys_change_and_restore_uses_original_baseline() {
        let baseline = "# 玩家😀\nrenderDistance:12\nrenderDistance:10\nsimulationDistance:2\nentityDistanceScaling:0.25\nmaxFps:144\nmodOption:keep:yes\n";
        let changed = transform_options(baseline, baseline, true).unwrap();
        assert_eq!(value(&changed, "renderDistance"), Some("6"));
        assert_eq!(value(&changed, "simulationDistance"), Some("2"));
        assert_eq!(value(&changed, "entityDistanceScaling"), Some("0.25"));
        assert_eq!(changed.matches("renderDistance:").count(), 1);
        assert!(changed.contains("maxFps:144\nmodOption:keep:yes\n"));
        assert_eq!(
            transform_options(&changed, baseline, true).unwrap(),
            changed
        );
        let restored =
            transform_options(&(changed + "soundVolume:0.5\n"), baseline, false).unwrap();
        assert_eq!(value(&restored, "renderDistance"), Some("10"));
        assert_eq!(value(&restored, "graphicsMode"), None);
        assert!(restored.contains("soundVolume:0.5\n"));
    }
    #[test]
    fn rejects_invalid_input_and_fixes_invalid_numeric_values() {
        assert!(transform_options("\0", "", true).is_err());
        assert!(transform_options("", &"x".repeat(MAX_TEXT + 1), false).is_err());
        let changed =
            transform_options("", "entityDistanceScaling:NaN\nrenderDistance:-1\n", true).unwrap();
        assert_eq!(value(&changed, "entityDistanceScaling"), Some("0.5"));
        assert_eq!(value(&changed, "renderDistance"), Some("6"));
    }
}
