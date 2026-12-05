# wow! Android port investigation

For the exact VS 2.4.11 release/Core/Krunch source, JNI, native dependency and licence audit, see [VS-ANDROID-REPORT.md](VS-ANDROID-REPORT.md). That evidence identifies the missing implementation sources; it does not claim a completed port.

Physics-port status: **blocked; this investigation does not implement an Android physics port**. The existing activation gate remains enabled. Separate Create-only compatibility work and the 2.11.5 preview are recorded in [WOW-CREATE-PREPARATION.md](WOW-CREATE-PREPARATION.md).

Requested scope: Minecraft 1.20.1 / Forge 47.4.2 / Android ARM64, with Create, Valkyrien Skies 2, Clockwork, Trackwork and Eureka Ships. Trackwork and Eureka are requested port targets, **not additions to the currently shipped wow! catalog**.

## Confirmed device failure

The supplied device report identifies Android 16, arm64-v8a and a 64-bit ARM process. The checked VS 2.4.11 JAR contains `libKrunchJniarm64.so` with ELF machine 183 but desktop glibc dependencies and no identified Android variant. Matching CPU architecture alone is insufficient: Android uses Bionic, not desktop glibc.

The production transaction downloads into a temporary directory, validates the JARs and dependencies, then performs native inspection **before** moving the mods into the instance. On this rejection, it removes temporary downloads and preserves the installed Minecraft/Forge instance. An empty mods directory after this failure is not evidence that the downloads never ran.

## Pinned source review

These are source snapshots inspected for feasibility, not a mutually compatible release set and not replacements for the exact published artifacts already tested in `WOW-ANDROID-VERIFICATION.txt`.

| Component | Source snapshot | Observations |
| --- | --- | --- |
| Valkyrien Skies 2 | [1de3cc3c1d26caaafaf7fb9654d68be812d46213](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/tree/1de3cc3c1d26caaafaf7fb9654d68be812d46213) | Public mod wrapper is LGPL-3.0. `common/build.gradle` obtains VS Core `impl`, `api`, `internal`, `util` as external dependencies. `settings.gradle` can substitute a separately supplied `vs-core` checkout. The inspected tree has no Krunch C/C++ implementation/build project. |
| Clockwork | [260c6a25ca6066f2a1ac141c628636ea3823b4bd](https://github.com/ValkyrienSkies/Clockwork/tree/260c6a25ca6066f2a1ac141c628636ea3823b4bd) | Apache-2.0 root licence. Depends on VS/Core, Create and Kelvin. Development properties reference VS `2.4.13+172e6d5460`, not the shipped wow! VS 2.4.11 artifact. A development rebuild must resolve this difference rather than silently replacing versions. |
| Trackwork | [702649650aa6bb630ce5fc71255c598d87240e57](https://github.com/Endalion/trackwork/tree/702649650aa6bb630ce5fc71255c598d87240e57) | Code is MIT with an explicit asset-directory exception. `assets/trackwork` declares All Rights Reserved. Forge manifest requires VS `[2.4,)` and Create `[6.0.0,6.1.0)`. Still needs working VS physics; it is not an independent Android physics replacement. |
| Eureka | [18344aebe29267ef162b6311c8db5fc67d09ac7f](https://github.com/ValkyrienSkies/Eureka/tree/18344aebe29267ef162b6311c8db5fc67d09ac7f) | Apache-2.0 root licence. Development properties reference VS `2.4.10+48c1fbdda1` and a specific Core revision. Ship simulation depends on VS; rebuilding Eureka alone does not replace Krunch. |
| Create | [588124239141029c5321afd38d20c2eaf872b32b](https://github.com/Creators-of-Create/Create/tree/588124239141029c5321afd38d20c2eaf872b32b) (`mc1.20.1/dev`) | `LICENSE.md` separates MIT code from All Rights Reserved assets. Rendering/Flywheel compatibility must be tested independently of VS physics; native compatibility alone does not certify rendering. |

GitHub organization/repository searches did not identify a matching public Android Krunch port or matching native source during this review. A request to `ValkyrienSkies/vs-core` returned 404 in this environment. **Neither fact proves that source/ports do not exist or establishes their licence.** Do not describe the native engine as open source merely because the mod wrapper has an open-source licence.

The reviewed VS development properties pin Core `1.1.0+2d6eb6ff55`, Krunch `1.0.0+6eb0d35353` and Krunch API `1.0.0+e0c015f294`. These are investigation leads, not proof of the exact dependencies in the shipped VS 2.4.11 JAR. Derive a future native build's exact API/JNI target from its selected artifacts.

## What is needed to implement the port

1. Obtain the matching native engine/JNI source and all required dependencies with terms permitting the intended build/distribution, **or** an upstream-provided Android `arm64-v8a` binary with matching JNI/API and permitted distribution terms. Do not solicit credentials or private repository tokens. See the draft below.
2. Build the native engine and its dependencies against the Android NDK/Bionic, with a declared minimum Android API. Address desktop-only threading, filesystem, linker and CPU assumptions. Check the complete ELF `DT_NEEDED` dependency chain, symbols, alignment/page-size compatibility and C++ runtime packaging. Merely compiling an empty JNI shim or renaming a desktop `.so` is not a physics port.
3. Integrate selection/loading of the correct Android binary into the matching Core/VS artifact. Verify all JNI signatures and actual initialization on Android Java 17. Keep desktop libraries separate; do not bypass the launcher gate as a substitute for this work.
4. Select a single compatible Forge 1.20.1 dependency set from actual built/published manifests for **all five mods**, plus required libraries. Preserve notices/source obligations and resolve permissions or alternative assets for any modified redistribution. An API key does not automatically grant modification rights to assets.
5. Test Create rendering on the chosen launcher renderer/device, then VS collision/assembly/save-reload, then Clockwork mechanisms, Trackwork suspension/tracks and Eureka steering/buoyancy. Test new worlds before existing saves, cancellation/retry/rollback and both cold and repeated starts. Record crashes, memory and measured frame times; do not guarantee an FPS boost.
6. Only after real Android tests, produce a separately labelled experimental build and update wow!'s catalog/verification evidence. Static ELF markers are preflight evidence, not gameplay certification.

Replacing the entire physics engine is an alternative engineering project, but requires reimplementing the matching Core/JNI and physics behavior used by these mods. No such replacement has been implemented or validated here.

## Draft upstream enquiry (not sent)

> We are investigating Android ARM64 support for Minecraft 1.20.1 / Forge 47.4.2 with Valkyrien Skies and its Clockwork, Trackwork and Eureka add-ons. The VS 2.4.11 artifact we checked contains an ARM64 Krunch library linked against desktop glibc, so it cannot be treated as an Android/Bionic binary.
>
> Is there an Android arm64-v8a build with matching Core/JNI available, or source/build access under terms allowing an Android port? Which exact Core, Krunch and Krunch API revisions should an Android target use? Please clarify native dependencies, minimum Android API, build instructions and redistribution/source-notice requirements. We will not label a desktop binary Android-compatible or bypass compatibility checks.

No upstream issue/message was posted, no third-party fork was created, and no modified mod binaries are distributed by this investigation. No working Android physics, rendering or gameplay claim is made.
