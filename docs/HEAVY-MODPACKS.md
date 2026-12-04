# Heavy modpack profile — experimental, not certified mod support

BLauncher 2.11.1 adds **Settings → Other → Heavy modpack profile** (off by default).
It applies on the next game launch, globally to instances launched while enabled.
It is a workload/memory preset, not an Android port of any Minecraft mod. No
before/after phone benchmark or successful five-mod gameplay test has been run.

## Actual changes

The real Rust core plans Java `-Xms` and `-Xmx` using one Android memory snapshot:

- Never exceed the existing user/instance maximum, or automatically increase it.
- Reserve 25% of total memory (bounded to 1024–2048 MiB) outside the heap.
- Additionally limit the heap to half of total memory, current available memory
  minus 512 MiB, and 6144 MiB (1024 MiB for a 32-bit process).
- Start with at most 512 MiB instead of committing the entire maximum initially.
- Reject a plan below 128 MiB with an actionable error rather than constructing
  invalid Java arguments. This is not a minimum RAM recommendation for these mods.
- Log selected/available/total memory, final Xms/Xmx and process bitness in the
  game launch log. Native allocations and other applications can still cause OOM.

The initial heap is allowed to grow; a smaller initial heap is not a promise of
less eventual RAM usage or less GC. No unsafe GC flag bundle, core overclock,
root requirement, thermal bypass, swap configuration or fake FPS counter is added.
JVM-only tools keep their existing launch behaviour.

The actual game `options.txt` is changed through Rust, with an Android
atomic-write/fsync/readback adapter:

| Option | Profile |
| --- | --- |
| Render distance | At most 6 chunks; preserve a smaller original value |
| Simulation distance | At most 4 chunks; preserve a smaller original value |
| Entity distance scaling | At most 0.5; preserve a smaller positive original value |
| Graphics | Fast (`graphicsMode:0`) |
| Clouds | Off |
| Particles | Minimal (`particles:2`) |
| Biome blend | 0 |
| Entity shadows | Off |

The first launch saves `.blauncher-heavy-options.txt` in **that game directory**.
Repeated launches do not replace the original baseline. Disabling the profile
restores only the eight owned keys on that instance's next launch, removing keys
that were originally absent and retaining unrelated current options. It then
deletes the baseline. Backups with an invalid header/oversized input fail closed.
Do not delete or modify this baseline if you want the original settings restored.
Edits to these eight keys while enabled are overridden; unrelated settings are not.
The ordinary launcher options serializer still normalizes order/comments as before.
FPS/VSync overrides use a separate backup and remain independent.

## The requested mod combination

- **Create**: matching loader, Minecraft version, dependencies and a compatible
  graphics/Flywheel path are required. This profile does not alter Flywheel.
- **Clockwork, Valkyrien Skies, Trackwork and Eureka Ships**: use mutually
  compatible releases, not simply the newest release of each. Ship/physics
  workloads and native-code requirements cannot be removed by lowering graphics.
- A native library for desktop Linux ARM64 is **not automatically an Android
  ARM64 library**; CPU architecture and Android/Bionic linkage both matter.
  No native physics binaries are downloaded, replaced or patched by this feature.
- Do not infer successful Android support from an APK building successfully.
  Renderer choice depends on the GPU/driver/mod release, so none is forced globally.
- These mods are not bundled/installed by the profile. CurseForge authorization
  remains a separate unresolved issue; no API bypass is included.

## Safe phone validation still needed

1. Back up existing worlds. Use a new instance and disposable test world.
2. Record phone model, RAM, GPU, Android version, Minecraft version, loader,
   Java runtime, renderer and the exact mod versions.
3. Test Create alone first, then Valkyrien Skies separately. Only add their
   compatible addons after both work. A missing native library must be resolved
   with an Android-compatible upstream build, not more heap or an FPS target.
4. Compare profile off/on using the same world, route and ship complexity;
   record measured FPS, stutters, memory pressure and thermal behaviour.
5. Start without shaders and with small ship/contraption counts. Large physics
   simulations may remain unplayable on a phone regardless of launcher settings.
6. Disable the profile and relaunch each affected instance to verify restoration.

## Validation

Rust tests cover heap bounds, current-availability/bitness limits, invalid snapshots,
option ownership, duplicate handling, Unicode, lower original distances, repeated
application, restoration and malformed input. JVM tests exercise the real Rust JNI
library with `-Xcheck:jni`, actual temporary-file backup/restore, independent game
directories, null/error recovery and independent FPS/VSync backups. Hosted Android
build/package checks must pass before an APK is described as build-verified.
These automated checks do not certify any of the requested mods on a phone.

## Published build verification

Source: `df047a1a5ad841f3fc5c09884895acf23430dd0a`.
[Hosted run 47440955601](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47440955601)
**SUCCESS**: Rust tests/clippy, real host-JNI JVM regressions (including
`HeavyModpackOptionsTest`), preservation/native FPS checks, Android assembly,
four ABI Rust libraries/new heavy-profile JNI exports, videos, linkage and signature.

[Experimental APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-df047a1a/BLauncher-fix-preview-universal-debug.apk)
— 459,761,803 bytes; GitHub asset SHA-256
`bf9bc7ba00378e43c52020b04d924cd0784b72595e66097ee8d5d9307428a3d0`.
Version: `2.11.1-rust-stage1-heavy-preview`, code `200066`.
This build is distributed directly through the release; the existing download
website/ZIP still describe the previous 2.11.0 stage-1 preview and were not changed.
No modpack/phone gameplay or before/after performance result is implied by CI.
