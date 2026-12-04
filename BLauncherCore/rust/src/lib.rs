//! BLauncher migration stage 1: platform-independent launcher domain operations.
//! This is not a Minecraft engine, FPS booster or completed Android UI rewrite.
mod bridge;
pub mod fps;
pub mod heavy;

pub const ABI_VERSION: i32 = 1;
