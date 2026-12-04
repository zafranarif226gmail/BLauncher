//! Real options-file transformations and measured-history rules. No FPS generation.
use std::fmt;

const MAX_OPTIONS_BYTES: usize = 4 * 1024 * 1024;
pub const MAX_HISTORY_CAPACITY: usize = 3600;

#[derive(Debug, PartialEq, Eq)]
pub enum Error {
    OptionsInput,
    OptionKey,
    HistoryCapacity,
}
impl fmt::Display for Error {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result {
        f.write_str(match self {
            Self::OptionsInput => "Invalid or oversized FPS options input",
            Self::OptionKey => "Unsupported FPS options key",
            Self::HistoryCapacity => "Invalid measured-history capacity",
        })
    }
}
impl std::error::Error for Error {}

fn validate_text(text: &str) -> Result<(), Error> {
    if text.len() > MAX_OPTIONS_BYTES || text.contains('\0') {
        return Err(Error::OptionsInput);
    }
    Ok(())
}

/// Read the last occurrence, matching Minecraft's existing launcher behaviour.
/// The Android filesystem adapter still owns atomic writes and legacy backups.
pub fn read_option(text: &str, key: &str) -> Result<Option<String>, Error> {
    validate_text(text)?;
    if key != "maxFps" && key != "enableVsync" {
        return Err(Error::OptionKey);
    }
    let prefix = format!("{key}:");
    Ok(text
        .lines()
        .filter_map(|line| line.strip_prefix(&prefix))
        .next_back()
        .map(str::to_owned))
}

/// Rewrite only the two owned settings. Targets are requests, never measurements.
/// Baseline values come from the existing per-game backup, not the last override.
pub fn transform_options(
    text: &str,
    original_max_fps: Option<&str>,
    original_vsync: Option<&str>,
    enabled: bool,
    target: i32,
    disable_vsync: bool,
) -> Result<String, Error> {
    validate_text(text)?;
    for value in [original_max_fps, original_vsync].into_iter().flatten() {
        // A malformed backup must not inject unrelated options into the game file.
        if value.len() > 4096 || value.contains(['\r', '\n', '\0']) {
            return Err(Error::OptionsInput);
        }
    }
    let mut lines: Vec<String> = text.lines().map(str::to_owned).collect();
    fn set(lines: &mut Vec<String>, key: &str, value: Option<&str>) {
        let prefix = format!("{key}:");
        lines.retain(|line| !line.starts_with(&prefix));
        if let Some(value) = value {
            lines.push(format!("{prefix}{value}"));
        }
    }
    let requested = target.clamp(1, 900).to_string();
    set(
        &mut lines,
        "maxFps",
        if enabled {
            Some(&requested)
        } else {
            original_max_fps
        },
    );
    set(
        &mut lines,
        "enableVsync",
        if enabled && disable_vsync {
            Some("false")
        } else {
            original_vsync
        },
    );
    // Match the existing adapter's normalized trailing-newline convention.
    Ok(lines.join("\n") + "\n")
}

/// The history contains measured windows only; unavailable clears, real zero stays.
/// No interpolation, cap lookup, delayed extrema or clamp to 900 is involved.
pub fn append_measured_sample(
    history: &[i32],
    sample: i32,
    capacity: usize,
) -> Result<Vec<i32>, Error> {
    if capacity == 0 || capacity > MAX_HISTORY_CAPACITY || history.len() > MAX_HISTORY_CAPACITY {
        return Err(Error::HistoryCapacity);
    }
    if history.iter().any(|value| *value < 0) {
        return Err(Error::OptionsInput);
    }
    if sample < 0 {
        return Ok(Vec::new());
    }
    let keep = history.len().min(capacity - 1);
    let mut result = Vec::with_capacity(keep + 1);
    result.extend_from_slice(&history[history.len() - keep..]);
    result.push(sample);
    Ok(result)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn override_changes_only_owned_keys_and_removes_duplicates() {
        let before = "maxFps:30\nfov:0.5\nmaxFps:60\nenableVsync:true\nserver:host:25565\n";
        assert_eq!(
            read_option(before, "maxFps").unwrap().as_deref(),
            Some("60")
        );
        assert_eq!(
            transform_options(before, Some("60"), Some("true"), true, 900, true).unwrap(),
            "fov:0.5\nserver:host:25565\nmaxFps:900\nenableVsync:false\n"
        );
    }
    #[test]
    fn restores_the_original_not_the_last_override() {
        let first = transform_options(
            "maxFps:144\nenableVsync:true\n",
            Some("144"),
            Some("true"),
            true,
            900,
            true,
        )
        .unwrap();
        let second = transform_options(&first, Some("144"), Some("true"), true, 120, true).unwrap();
        let restored =
            transform_options(&second, Some("144"), Some("true"), false, 120, true).unwrap();
        assert_eq!(restored, "maxFps:144\nenableVsync:true\n");
    }
    #[test]
    fn absent_originals_are_removed_not_invented() {
        let changed =
            transform_options("soundCategory_master:0.8\n", None, None, true, 30, true).unwrap();
        assert_eq!(
            transform_options(&changed, None, None, false, 30, true).unwrap(),
            "soundCategory_master:0.8\n"
        );
    }
    #[test]
    fn target_bounds_and_optional_vsync_override_match_existing_settings() {
        let low = transform_options("", None, Some("true"), true, i32::MIN, true).unwrap();
        assert_eq!(low, "maxFps:1\nenableVsync:false\n");
        let high = transform_options(&low, None, Some("true"), true, i32::MAX, false).unwrap();
        assert_eq!(high, "maxFps:900\nenableVsync:true\n");
    }
    #[test]
    fn crlf_unicode_blank_lines_and_colons_are_preserved_as_values() {
        let before = "# 玩家\r\n\r\nresourcePacks:[\"file/a:b.zip\"]\r\nmaxFps:60\r\n";
        let after = transform_options(before, Some("60"), None, true, 120, false).unwrap();
        assert_eq!(
            after,
            "# 玩家\n\nresourcePacks:[\"file/a:b.zip\"]\nmaxFps:120\n"
        );
    }
    #[test]
    fn unsafe_inputs_fail_before_a_plan_is_returned() {
        assert_eq!(read_option("", "server"), Err(Error::OptionKey));
        assert_eq!(
            read_option("maxFps:60\0", "maxFps"),
            Err(Error::OptionsInput)
        );
        assert_eq!(
            read_option(&"x".repeat(MAX_OPTIONS_BYTES + 1), "maxFps"),
            Err(Error::OptionsInput)
        );
        assert_eq!(
            transform_options("", Some("60\nfov:1"), None, false, 60, false),
            Err(Error::OptionsInput)
        );
    }
    #[test]
    fn history_has_no_stale_extrema_or_target_clamp() {
        let mut history = Vec::new();
        for sample in [900, 1, 60, 45] {
            history = append_measured_sample(&history, sample, 3).unwrap();
        }
        assert_eq!(history, [1, 60, 45]);
        assert_eq!(history.iter().max(), Some(&60));
        history = append_measured_sample(&history, 1234, 3).unwrap();
        assert_eq!(history, [60, 45, 1234]);
    }
    #[test]
    fn unavailable_and_zero_are_distinct() {
        assert_eq!(
            append_measured_sample(&[60], -1, 15).unwrap(),
            Vec::<i32>::new()
        );
        assert_eq!(append_measured_sample(&[], 0, 15).unwrap(), [0]);
        assert_eq!(append_measured_sample(&[60, 120], 30, 1).unwrap(), [30]);
    }
    #[test]
    fn history_is_bounded_and_rejects_bad_capacity_or_negative_history() {
        let mut history = Vec::new();
        for sample in 1..=30 {
            history = append_measured_sample(&history, sample, 15).unwrap();
        }
        assert_eq!(history, (16..=30).collect::<Vec<_>>());
        assert_eq!(
            append_measured_sample(&[], 1, 0),
            Err(Error::HistoryCapacity)
        );
        assert_eq!(
            append_measured_sample(&[], 1, MAX_HISTORY_CAPACITY + 1),
            Err(Error::HistoryCapacity)
        );
        assert_eq!(
            append_measured_sample(&[-1], 1, 15),
            Err(Error::OptionsInput)
        );
    }
}
