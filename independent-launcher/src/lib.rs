//! Independently authored launcher domain. No JNI, inherited launcher or network dependencies.
//! These types do NOT execute Minecraft, authenticate users, or secure arbitrary filesystem I/O.
use std::collections::HashSet;
use std::fmt;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, PartialEq, Eq)]
pub struct Error(pub &'static str);
impl fmt::Display for Error {
    fn fmt(&self, f: &mut fmt::Formatter<'_>) -> fmt::Result { f.write_str(self.0) }
}
impl std::error::Error for Error {}
pub type Result<T> = std::result::Result<T, Error>;

/// Portable identifier, not a display name or arbitrary relative path.
#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub struct InstanceId(String);
impl InstanceId {
    pub fn new(value: &str) -> Result<Self> {
        if value.is_empty() || value.len() > 64 || !value.bytes().all(|b| b.is_ascii_alphanumeric() || b == b'-' || b == b'_') {
            return Err(Error("instance ID must contain 1–64 ASCII letters, digits, '-' or '_'"));
        }
        Ok(Self(value.to_owned()))
    }
    pub fn as_str(&self) -> &str { &self.0 }
}

/// Lexical install destination. Actual installer must additionally enforce no-follow,
/// handle-relative filesystem access; PathBuf::join alone does not stop symlink races.
#[derive(Debug, Clone, PartialEq, Eq, Hash)]
pub struct RelativePath(String);
impl RelativePath {
    pub fn new(value: &str) -> Result<Self> {
        if value.is_empty() || value.len() > 1024 || value.contains(['\\', ':']) || value.chars().any(char::is_control) {
            return Err(Error("invalid portable relative path"));
        }
        for part in value.split('/') {
            if part.is_empty() || part == "." || part == ".." || part.ends_with(['.', ' ']) {
                return Err(Error("empty, absolute or traversal path component"));
            }
            // Avoid device filenames/aliases on portable storage; case-insensitive.
            let stem = part.split('.').next().unwrap_or("").to_ascii_uppercase();
            if matches!(stem.as_str(), "CON" | "PRN" | "AUX" | "NUL") ||
                ((stem.starts_with("COM") || stem.starts_with("LPT")) && stem.len() == 4 && matches!(stem.as_bytes()[3], b'1'..=b'9')) {
                return Err(Error("reserved path component"));
            }
            if part.contains(['<', '>', '"', '|', '?', '*']) { return Err(Error("nonportable path component")); }
        }
        Ok(Self(value.to_owned()))
    }
    pub fn as_str(&self) -> &str { &self.0 }
    pub fn under(&self, root: &Path) -> PathBuf { root.join(&self.0) }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Sha256([u8; 32]);
impl Sha256 {
    pub fn parse(hex: &str) -> Result<Self> {
        if hex.len() != 64 || !hex.bytes().all(|b| b.is_ascii_hexdigit()) { return Err(Error("SHA-256 requires 64 hex digits")); }
        let mut bytes = [0; 32];
        for (i, out) in bytes.iter_mut().enumerate() {
            *out = u8::from_str_radix(&hex[2*i..2*i+2], 16).map_err(|_| Error("invalid hash"))?;
        }
        Ok(Self(bytes))
    }
    /// Compare externally calculated digest; hashing/download verification is not implemented here.
    pub fn matches(&self, actual: &[u8; 32]) -> bool { &self.0 == actual }
}

#[derive(Debug, Clone)]
pub struct Artifact {
    pub destination: RelativePath,
    pub bytes: u64,
    pub sha256: Sha256,
}
#[derive(Debug, Clone)]
pub struct InstallPlan {
    artifacts: Vec<Artifact>,
    total_bytes: u64,
}
impl InstallPlan {
    pub fn new(artifacts: Vec<Artifact>, available_bytes: u64) -> Result<Self> {
        if artifacts.is_empty() || artifacts.len() > 100_000 { return Err(Error("invalid artifact count")); }
        let mut destinations = HashSet::new();
        let mut total = 0u64;
        for item in &artifacts {
            // Conservative case-insensitive collision check for portable Android storage.
            if !destinations.insert(item.destination.as_str().to_lowercase()) { return Err(Error("duplicate destination")); }
            if item.bytes == 0 { return Err(Error("empty artifact")); }
            total = total.checked_add(item.bytes).ok_or(Error("install size overflow"))?;
        }
        // Reject file/directory aliasing such as 'libraries/a' and 'libraries/a/b.jar'.
        for path in &destinations {
            for (i, _) in path.match_indices('/') {
                if destinations.contains(&path[..i]) { return Err(Error("file/directory destination conflict")); }
            }
        }
        // Budget a complete staging copy plus final files. This is planning, not a disk reservation.
        let budget = total.checked_mul(2).ok_or(Error("staging size overflow"))?;
        if budget > available_bytes { return Err(Error("insufficient space for staging and installation")); }
        Ok(Self { artifacts, total_bytes: total })
    }
    pub fn artifacts(&self) -> &[Artifact] { &self.artifacts }
    pub fn total_bytes(&self) -> u64 { self.total_bytes }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Abi { Arm64, Arm32, X86_64, X86 }
#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct Runtime { pub java_major: u16, pub abi: Abi }
impl Runtime {
    pub fn validate(self, required_java: u16, device_abi: Abi) -> Result<Self> {
        // Deliberately exact until a tested compatibility matrix exists.
        if required_java < 8 || self.java_major != required_java { return Err(Error("Java runtime mismatch")); }
        if self.abi != device_abi { return Err(Error("runtime ABI mismatch")); }
        Ok(self)
    }
}

/// No token fields, environment inheritance or shell command string. This is an
/// offline launch skeleton only; version rules, auth, natives and Android bridges remain TODO.
#[derive(Debug, Clone)]
pub struct LaunchSpec {
    pub instance: InstanceId,
    pub runtime: Runtime,
    pub required_java: u16,
    pub device_abi: Abi,
    pub max_memory_mib: u32,
    pub available_memory_mib: u32,
    pub main_class: String,
    pub classpath: Vec<RelativePath>,
}
#[derive(Debug, PartialEq, Eq)]
pub struct LaunchPlan { pub arguments: Vec<String>, pub working_directory: PathBuf }
impl LaunchSpec {
    pub fn plan(&self, instances_root: &Path) -> Result<LaunchPlan> {
        self.runtime.validate(self.required_java, self.device_abi)?;
        if self.max_memory_mib < 256 || self.max_memory_mib > 16384 || self.max_memory_mib > self.available_memory_mib.saturating_sub(512) {
            return Err(Error("unsafe memory allocation; reserve at least 512 MiB"));
        }
        if self.main_class.len() > 256 || self.main_class.split('.').any(|part| {
            let mut b = part.bytes();
            !matches!(b.next(), Some(c) if c.is_ascii_alphabetic() || c == b'_' || c == b'$') ||
                !b.all(|c| c.is_ascii_alphanumeric() || c == b'_' || c == b'$')
        }) { return Err(Error("invalid Java main class")); }
        if self.classpath.is_empty() || self.classpath.len() > 100_000 { return Err(Error("invalid classpath count")); }
        if !instances_root.is_absolute() || instances_root.to_str().is_none() { return Err(Error("instance root must be absolute UTF-8")); }
        let work = instances_root.join(self.instance.as_str());
        let entries: Vec<String> = self.classpath.iter().map(|p| p.under(&work).to_string_lossy().into_owned()).collect();
        // Android uses ':' as separator. Reject roots that could inject another entry.
        if entries.iter().any(|p| p.contains(':') || p.chars().any(char::is_control)) { return Err(Error("invalid classpath root")); }
        Ok(LaunchPlan {
            arguments: vec![format!("-Xmx{}M", self.max_memory_mib), "-cp".into(), entries.join(":"), self.main_class.clone()],
            working_directory: work,
        })
    }
}

/// Loading is driven by work events, not timers or fabricated percentages.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Loading {
    Idle,
    Checking,
    Installing { done: u64, total: u64 },
    Preparing,
    Ready,
    Failed(String),
    Cancelled,
}
#[derive(Debug, Clone, Copy)]
pub enum Event { Begin, Install { total: u64 }, Progress { done: u64 }, Verified, Prepared, Cancel }
impl Loading {
    pub fn apply(&mut self, event: Event) -> Result<()> {
        let next = match (&*self, event) {
            (Self::Idle | Self::Failed(_) | Self::Cancelled, Event::Begin) => Self::Checking,
            (Self::Checking, Event::Install { total }) if total > 0 => Self::Installing { done: 0, total },
            (Self::Installing { done: old, total }, Event::Progress { done }) if done >= *old && done <= *total => Self::Installing { done, total: *total },
            (Self::Installing { done, total }, Event::Verified) if done == total => Self::Preparing,
            (Self::Preparing, Event::Prepared) => Self::Ready,
            (Self::Checking | Self::Installing { .. } | Self::Preparing, Event::Cancel) => Self::Cancelled,
            _ => return Err(Error("invalid loading transition")),
        };
        *self = next;
        Ok(())
    }
    pub fn fail(&mut self, message: &str) -> Result<()> {
        if !matches!(self, Self::Checking | Self::Installing { .. } | Self::Preparing) { return Err(Error("no active work to fail")); }
        // Callers must supply a safe diagnostic, never credentials or URL query strings.
        *self = Self::Failed(message.chars().take(160).collect());
        Ok(())
    }
}

/// Original BLauncher presentation tokens; existing approved doorway-B remains the logo.
pub mod theme {
    pub const BACKGROUND: &str = "#001e15";
    pub const FOREGROUND: &str = "#fff8e4";
    pub const ACCENT: &str = "#12b87b";
    pub const CREDIT: &str = "Made by Arif the gamer and other developer";
}

/// Independently authored Rust presentation and Android adapter.
pub mod shell;
#[cfg(target_os = "android")]
mod android;
