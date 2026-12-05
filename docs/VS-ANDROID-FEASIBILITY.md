# Valkyrien Skies on Android: technical feasibility and BLauncher proposal

**Report date:** 2026-12-03 (session date).  
**Target:** Android 11+ / API 30 minimum, arm64-v8a / AArch64, Minecraft 1.20.1, Forge **47.4.2**, Android-compatible **OpenJDK 17**, 64-bit process.  
**Decision:** **Conditional engineering feasibility, not demonstrated compatibility. Continue investigation and source-access work; do not activate an Android ship preset yet.**

## 1. Executive finding

Upstream's decision not to prioritize mobile is **not** a technical proof that the port is impossible. There is concrete evidence supporting further work:

1. The existing engine already has an AArch64 Linux binary. CPU architecture is therefore not the sole obstacle; the observed Android blocker is its GNU/glibc runtime, with further ABI/runtime issues still to audit.
2. A VS contributor explicitly described compiling Android **Krunch and PhysX** as doable, but not prioritized. This is an upstream engineering statement, **not our successful build**: [issue 1978, comment 5612730456](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/issues/1978#issuecomment-5612730456).
3. Public PhysX 4.1 source contains Android ARM64 build configuration. Public Jolt source contains Android ARM64 unit-test/sample projects. Neither is established as the exact revision/fork used in this Krunch release, and neither replaces the missing Krunch glue, voxel/ship physics implementation, JNI bridge or Core integration.
4. Public VS wrapper and addon sources can be inspected and modified subject to their terms. Real addon source compilations already succeeded, but those results do not validate Android physics or integrated gameplay.
5. That same upstream issue later points to a Minecraft project called **Valdroid**, providing a potentially useful collaboration/artifact lead. Its native implementation, licence and provenance were **not** verified in this investigation.

**Principal obstacle:** we do not have the matching complete Krunch native implementation/build graph, and the matching complete Core implementation sources were not obtained from the checked public paths. This is an **access/provenance/licensing gate**, not a finding that NDK/Bionic physics is inherently impossible.

**Recommended route:** pursue an upstream-maintained Android build or authorized access to the matching engine/Core source, investigate Valdroid with the same provenance standards, and do independent ABI/NDK feasibility work meanwhile. A reimplementation using a different physics engine is a separate, larger project and cannot be advertised as rebuilding Krunch or preserving its physics by default.

The detailed gated plan is [VS-ANDROID-ROADMAP.md](VS-ANDROID-ROADMAP.md). Machine evidence is [VS-ANDROID-FEASIBILITY-EVIDENCE.json](VS-ANDROID-FEASIBILITY-EVIDENCE.json).

## 2. Scope, method and evidence limits

### Work actually performed for this report

- Reused the committed exact-release, published-JAR, Maven-source and real NDK `llvm-readelf` evidence, rather than inferring architecture or source identity from filenames.
- Rechecked the public VS organization repository listing, named source-repository endpoints and bounded repository/code/issue searches. The listing returned 26 public repositories; the reviewed response/searches did not identify a matching native engine source repository. `vs-core`, `Krunch` and `physics_api_krunch` repository endpoints returned 404. These observations do not establish universal or permanent source unavailability.
- Read public upstream discussions on Android, native builds, Core access and custom-build distribution. Contributor comments are attributed statements, not an automatic licence grant or runtime test.
- Downloaded and **read only** the pinned Clockwork, Trackwork and Eureka source archives; scanned JVM imports, force/constraint integration, platform/API references and build properties. No upstream code from those archives was executed in this investigation.
- Inspected public PhysX/Jolt trees, selected platform build files and licence text.
- Ran a credential-free hosted **metadata-only** Valdroid lead probe. It downloaded no port binary and ran no installer. Public CurseForge page: HTTP **403**; Modrinth `valdroid` project: **404**; Modrinth search: **0 hits**. This is an unresolved lead, **not** proof the project is absent or invalid. Evidence job [47486234224 / 145568419376](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47486234224/job/145568419376) succeeded at collecting those observations.
- Reviewed current BLauncher wow! catalog, dependency validator, native preflight, installer and transactional installation code. No launcher runtime code or existing installation was changed for this report.

### What has not been done

No new Krunch/VS/native build, Android JVM JNI execution, Forge startup, physics simulation, rendering test, stability run or phone test was performed for this feasibility investigation. Previous addon compilation results are historical evidence only. No claim of an Android-compatible artifact or release is made.

The existing five native resources are fully listed below, but **a complete native dependency closure cannot honestly be claimed**: static linkage, engine/vendor forks, generated code and optional runtime-loaded components cannot be reconstructed reliably from `DT_NEEDED` or wrapper interfaces alone. Windows import tables and Mach-O load commands were not parsed by the earlier ELF-focused tooling. These are explicit follow-up audit tasks, not hidden assumptions.

### Primary reproducible evidence

- [VS-ANDROID-AUDIT.json](VS-ANDROID-AUDIT.json): exact source/artifact/Maven/JNI/ELF observations; final audit driver `4cbbf3f675df6bd7953ceca5dd5221a6b68069f8`, [run 47465648608](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47465648608).
- [VS-ANDROID-REPORT.md](VS-ANDROID-REPORT.md), [VS-DEPENDENCIES-LICENCES.md](VS-DEPENDENCIES-LICENCES.md): original blocked-port audit and rights boundaries.
- [MOD-FORGE-DOWNLOADS.json](MOD-FORGE-DOWNLOADS.json): real addon build hashes, including the successful external-Architectury Clockwork variant.
- [OFFICIAL-FORGE-1.20.1-DOWNLOADS.json](OFFICIAL-FORGE-1.20.1-DOWNLOADS.json): official published JAR metadata/hashes/dependencies, **not** BLauncher Android builds.
- New feasibility JSON: source scan counts, individual source file hashes/line references, upstream comment URLs, independent engine-source pins, public lead probe and reviewed launcher file hashes.

## 3. Exact source availability and identity

### 3.1 VS wrapper

Pinned [VS 2.4.11 source](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/tree/9a09dd2609d482948f261a02c8103c1ba44ba5c1):

`9a09dd2609d482948f261a02c8103c1ba44ba5c1`

The previous audit inventoried 838 available checkout files. No native implementation/build candidates or submodule gitlinks were found; `.gitmodules` is empty. Gradle optionally substitutes an external `./vs-core` checkout, which is not supplied as part of that release tree. The Forge build shades Core and the physics adapter/API from Maven. Building only this wrapper against the same Maven binaries would still package the desktop physics engine.

Exact component pins:

| Component | Version | Available source observed |
| --- | --- | --- |
| Core API | `1.1.0+cf208d8b56` | Source classifier 200; 97 JVM files |
| Core internal interfaces | `1.1.0+cf208d8b56` | Source classifier 200; 65 JVM files |
| Core util | `1.1.0+cf208d8b56` | Source classifier **404** |
| Core impl | `1.1.0+cf208d8b56` | Source classifier **404** |
| `physics_api_krunch` | `1.0.0+69647b99c1` | Source classifier 200; 37 JVM files; JNI declarations/loader, not native implementation |
| `physics_api` | `1.0.0+e0c015f294` | Source classifier 200; 59 JVM files; interfaces/data types, not engine implementation |

None of the inspected available source classifiers contained native implementation/build entries or embedded source archives. All six checked POMs had empty licence/SCM/project-source metadata. Missing metadata is **not** proof no licence exists, but cannot be treated as an unrestricted grant.

The adapter Maven JAR contains **byte-identical copies of all five native files in the published VS JAR**. That establishes payload provenance to the checked adapter artifact. The adapter suffix `69647b99c1` is **not established as the native C++ engine Git revision**.

### 3.2 Exactly what source/build information is missing

For the ARM64 payload identified in section 4, obtain:

- Native Krunch implementation: rigid bodies, voxel/compound collision shapes and cooking, constraints/joints, forces, scene/step logic and native handle management as applicable to that actual implementation.
- Matching JNI implementation or binding generator/templates, including struct/direct-buffer layouts and compiler definitions.
- Complete native dependency manifest: PhysX version/fork/patches and any other statically linked or dynamically loaded components; backend selection and defaults; CPU/GPU requirements; code generators and downloadable build inputs.
- The build entry points and toolchain settings that produced the current payload: source revisions, C++ standard, compiler, optimization/FP/SIMD settings, threading, RTTI/exceptions and C++ runtime linkage.
- Matching Core implementation/util source, or an upstream-owned patch/build path and adequate integration/debug interfaces. **Core source may not need extensive modification if the upstream binary accepts a correct replacement JNI payload**, but that is a hypothesis, not verified evidence. Core source is required if initialization/loading or implementation ABI cannot be maintained externally.
- Express source-access, modification and Android binary/source distribution terms for the native engine and its dependencies, plus applicable notices/source obligations.

A public older Kotlin adapter fork is not the matching native implementation. A glibc shim, ARM64 Linux chroot screenshot or wrapper-only rebuild does not supply the missing Android-native source/build evidence.

## 4. Desktop-specific native inventory

### 4.1 Every native resource identified in the audited VS artifact

| Resource | Bytes | SHA-256 | Android finding |
| --- | ---: | --- | --- |
| `KrunchJni64.dll` | 7,708,672 | `920414766fbbb098cc62bfe6729edbd581b716c9f6988a44b264396e8853d07e` | Windows resource; not Android ELF. Import closure not audited here. |
| `libKrunchJni64.dylib` | 7,068,336 | `c7115019707c075cb1f1eb3d9c29440a2c6ace76d0d8dd7322c3e64c0e4222d0` | macOS resource; not Android ELF. Load-command closure not audited here. |
| `libKrunchJniarm64.dylib` | 5,497,968 | `a3aea55296c4624f52a475dd5c14ddd4b6261bd46cbc489dc1e3ef500d2c3dfa` | ARM64 macOS resource, not Android/Bionic. |
| `libKrunchJni64.so` | 7,954,784 | `41793c0fc48ee1feb0780fb57a7a6c47c43ddae9d39d4006b21703bd5e0a7222` | ELF x86-64 and glibc; wrong CPU/runtime for the target. |
| `libKrunchJniarm64.so` | 5,962,784 | `02e49e0e679445803b14d1291c51194438b2a45e04e3c2fcab760186dad2bbbb` | ELF64 AArch64 **but glibc**, not Android/Bionic. |

Real NDK **27.2.12479018** `llvm-readelf` observed these dependencies:

| Desktop ELF `DT_NEEDED` | Where observed | Required port treatment, not a binary rename |
| --- | --- | --- |
| `libc.so.6` | ARM64 and x86-64 | Recompile against Bionic; audit every imported symbol and feature/API availability. |
| `libm.so.6` | ARM64 and x86-64 | Android `libm`/NDK implementation; test FP, denormals and numerical behavior. |
| `libpthread.so.0` | ARM64 and x86-64 | Android pthread APIs are provided through Bionic libc; audit affinity, priorities, synchronization and TLS semantics. |
| `libdl.so.2` | ARM64 and x86-64 | Android `libdl` APIs and linker namespace/search behavior; validate actual child JVM process. |
| `ld-linux-x86-64.so.2` | x86-64 only | GNU desktop loader, not Android `linker64`; never copy it into an Android physics package. |

No separate `libstdc++.so.6` or `libc++_shared.so` is listed in this observed ARM64 `DT_NEEDED`. **That does not prove the engine has no C++ runtime or that one can safely be omitted**; it may be statically linked or otherwise incorporated. Resolve the real build graph, undefined/versioned symbols and ownership of runtime state before choosing linkage.

PhysX is identified as an engine dependency by the attributed upstream Android discussion, **not by a separately named PhysX `.so` in this release's `DT_NEEDED`**. Its exact linkage, fork and source revision remain unknown. Do not invent a dependency on Bullet, a specific PhysX version, CUDA or Jolt merely from third-party descriptions or backend labels.

### 4.2 Other native/platform surfaces

- **JVM:** the game needs Android-compatible ARM64 Java 17, including its own native dependency closure. A desktop Linux Java tarball is not sufficient.
- **Minecraft/LWJGL:** GLFW/window/input, OpenGL translation and OpenAL/audio are separate from ship physics. VS sound mixins import OpenAL and its keybindings import GLFW. Clockwork scanner renderers import GL11/GL30. Their supported functions must be tested through BLauncher's selected Android renderer/runtime. The `.java` imports alone do not establish which native binary is loaded.
- **Netty/direct memory:** Core declares Netty buffer dependencies and the JNI layer passes direct buffers. Audit native transports/optional extractors in the actual resolved game classpath; the checked POMs do not prove they are required or absent. Do not relabel Netty's Java buffer module as a known extra `.so`.
- **Transitive/shaded code:** Core POMs contain mixed JOML, Netty, Kotlin and Guava versions; Core impl even declares some Kotlin versions as `unspecified`. Final Gradle resolution and shaded bytecode are authoritative, not a hand-unioned list of POM declarations.
- **Optional runtime loads and static libraries:** the current evidence cannot enumerate them completely. Obtain link maps/SBOM, inspect undefined symbols/`dlopen` call sites and capture loaded mappings during controlled tests.

## 5. Legal and technical portability matrix

This is an engineering/licence inventory, not legal advice or a claim to grant third-party rights.

| Component | Legal/source position | Technical conclusion |
| --- | --- | --- |
| Public VS wrapper | Reviewed source root is LGPL-3.0; retain exact terms/notices and corresponding-source/relinking obligations as applicable. Published Forge metadata says Apache-2.0, a discrepancy requiring clarification, not permission to pick the less restrictive label. | Java/Forge/loading patches are feasible to develop from available source. Wrapper rebuilding alone does not port physics. |
| Core API/internal | Sources available, but checked Maven POM/source archives did not establish complete licensing. | Enough to inspect contracts and develop compile-time probes; insufficient to assert the implementation has been ported. |
| Core impl/util | Matching source classifiers unavailable; public discussion describes Core as closed/restricted-access. | Existing binaries may be usable unchanged if JNI/loader contracts hold, but internal ABI, initialization and debugability are risks. Seek matching source/access or upstream build support. |
| Krunch native/JNI | A contributor describes a custom closed-source C++ engine in [issue 1052](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/issues/1052); source rights/build inputs not obtained. | NDK port is plausible, but **cannot be implemented from the reviewed available source alone**. Do not invent the missing code or ship a replacement under the same identity. |
| PhysX | Public SDK sources exist with redistribution conditions; inspected PhysX 4.1 root text permits source/binary redistribution with conditions. Selected native subcomponents, GPU modules, third-party files and exact Krunch fork must be audited separately. | Android ARM64 precedent exists; matching revision and legacy build modernization remain necessary. Public SDK alone is not Krunch. |
| Jolt | Inspected public root MIT licence; preserve notices. | Android sample/unit-test targets exist. VS exposes a `KRUNCH_JOLT` label, but the Krunch backend bridge is not provided by the public Jolt project. Not a drop-in substitution. |
| Clockwork / Eureka | Reviewed roots Apache-2.0, subject to bundled-component/notice review. | JVM source builds succeeded. Native physics, implementation-level API coupling and rendering remain unverified on Android. |
| Trackwork | MIT code **excludes ARR assets**. | Code can be investigated/modified under its terms; publishing a complete rebuilt asset-containing JAR needs permission. Lack of asset permission does not prevent a private code audit. |
| Create | MIT code with a separate asset boundary; retain original terms. | Renderer/Flywheel integration needs its own Android testing. Official-file links do not constitute our rebuilt Android port. |
| Kelvin | Inspected public source at Clockwork's build pin has Apache-2.0 root. | Additional gas framework dependency with its own VS/Core pins. Exact official 0.5.2 runtime source/provenance must be aligned before certification. |

[Issue 1649](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/issues/1649) discusses restricted Core access and a collaboration path. [Issue 2001](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/issues/2001) contains contributor guidance permitting LGPL VS forks and mentions historical handling of bundled Krunch. Neither discussion supplies the missing native implementation, nor is it a blanket new licence to modify/relicense every native/static component. Use them as concrete upstream questions, not as excuses to stop or as universal clearance.

## 6. Can Krunch be adapted to NDK/Bionic?

**Conditional answer: yes, technically credible; not yet proven for the matching complete engine.**

### Positive evidence and its limits

- Existing AArch64 build: native ARM64 code generation is already supported in some desktop build. It does not prove Android syscall/ABI/linker compatibility.
- [PhysX 4.1 source pin `a2c0428acab643e60618c681b501e86f7fd558cc`](https://github.com/NVIDIAGameWorks/PhysX/tree/a2c0428acab643e60618c681b501e86f7fd558cc) includes `physx/buildtools/presets/public/android-arm64-v8a.xml` and `physx/source/compiler/cmake/android/`. The legacy preset names API 19 even for ARM64: **do not copy it literally**. Modern arm64-v8a requires an appropriate supported API/toolchain; this project targets **API 30**, with modern NDK/page-size validation.
- Current inspected [PhysX tree `f87feb8a733d81fe168e427656bdcc11be104187`](https://github.com/NVIDIA-Omniverse/PhysX/tree/f87feb8a733d81fe168e427656bdcc11be104187) does not expose the same Android platform build tree. This reinforces the need to identify the matching SDK/fork rather than select the newest version blindly.
- [Jolt source pin `f360d4aa3ae05b49744e1075b0ff968d7fda0f2b`](https://github.com/jrouwe/JoltPhysics/tree/f360d4aa3ae05b49744e1075b0ff968d7fda0f2b) has `Build/Android/UnitTests`, `Samples` and `PerformanceTest`; the inspected unit-test Gradle file includes arm64-v8a. Those projects are evidence of a component port path, **not tests executed by us**.

### Minimum native engineering work to investigate

1. **Build graph/toolchain:** compile genuine engine/JNI sources using NDK Clang, `CMAKE_SYSTEM_NAME=Android`, `ANDROID_ABI=arm64-v8a`, API 30 and a pinned NDK. NDK 27.2.12479018 is the existing inspection baseline; using a newer toolchain is an explicit measured change, not an assumption. Native C++ standard/flags must come from the matching source, not guesswork.
2. **OS abstraction:** audit GNU-only functions, symbol versions, dynamic loading, file mapping, aligned allocations, timers, atomics, TLS and thread scheduling/affinity. Replace only actual nonportable calls with Bionic-supported equivalents. Preserve clock units, synchronization and allocation alignment.
3. **C++ runtime:** choose one deliberate `libc++` strategy across native modules. For shared linkage, pin/test one compatible `libc++_shared.so`; never overwrite a launcher's unrelated runtime globally. For static linkage, isolate allocation ownership/exceptions and do not exchange STL objects across library boundaries. Check RTTI/exceptions consistently. Neither choice is automatically safe.
4. **CPU/SIMD/numerics:** remove unsupported x86-only build selections and use vetted ARM64 paths. Validate strict baseline FP behavior, FMA, rounding/denormals and determinism assumptions before changing vectorization/fast-math. Preserve physical constants, force frames, timesteps, solver iterations and collision tolerances.
5. **Linking/page size:** Android's linker and actual process namespace must resolve the full closure. No glibc SONAMEs or GNU symbol versions. Verify Android API-level imports and all `PT_LOAD` alignments. Plan 4 KiB and 16 KiB page-size operation, including packaging alignment and any bundled C++ runtime. Android 16 alone does not tell us the phone's actual page size; measure it.
6. **JNI:** preserve generated method descriptors and registration contracts, native handle lifetimes and direct-buffer layouts. Never convert a pointer through a Java `int`. Audit buffer capacity/alignment, struct packing, endian assumptions, finite inputs and native-to-Java exceptions. Native worker callbacks need valid per-thread `JNIEnv` attachment/detachment; do not cache a foreign-thread `JNIEnv` or leak local/global refs.
7. **Process boundary:** load physics in **Minecraft's Java 17 process/classloader**, not merely BLauncher's Android ART UI VM. `JavaVM`, `jobject`, native handles and loaded-library state cannot be shared between those processes. An ART JNI smoke test is insufficient.
8. **Packaging/loading:** use a dedicated Android resource/variant with an authenticated provenance manifest, not a renamed desktop file. Prefer an installed read-only native payload for initial test builds, then validate any app-private extraction strategy against actual Android executable-mapping/linker restrictions. Never assume external storage or a writable directory is loadable.

### Unresolved JNI evidence

The real release contains **141 Java native declarations** in the Krunch namespace. Each inspected Linux ELF exposes **131 defined JNI-name exports**; **11 declarations** had no matching short/long name export in the static audit. One cannot infer a simple equality relationship between those counts or automatically declare the desktop mod broken. Trace call paths, possible registration and actually used APIs with upstream before implementing an ABI gate. Record every descriptor and require actual tests for needed methods. Do not add no-op native stubs.

Available loader source already has an Android-detection branch based on `java.runtime.name`, as well as OS/architecture dispatch and temporary extraction. Android detection written for one VM is not proof it recognizes BLauncher's OpenJDK process correctly. Correct process/ABI discovery and a successful real engine self-test must replace assumptions, **not** replace safety checks with `true`.

## 7. Trackwork, Clockwork and Eureka integration audit

The new source scan reads upstream **unpatched** sources, so it intentionally rediscovers the AWT reference removed by the existing Clockwork preparation patch. Source-file counts differ from compiled class counts and must not be conflated.

| Mod | Source pin / JVM source files scanned | Important coupling |
| --- | --- | --- |
| Clockwork 0.5.7.2 | `cae8bb20678c29d383dc2952c28d39c4dd837fba` / **695** | Core API **and impl/internal/obfuscated shadow types**, PhysShip/physics listeners, joints, Create, Kelvin, rendering/mixins |
| Trackwork 1.2.4 source | `a9c4c8dc42b5cf9dbbda976ef52dceeaf37622c9` / **70** | Core API **and impl/internal types**, `physics_api.PoseVel`, physics entities, joints, raycasts, suspension/force controllers, Create |
| Eureka 1.6.4 source | `4228d9b742407f1fcca14f26593b5c011cb5c814` / **57** | Ship physics/server tick listeners, attachments, transforms, Core internal/config/util types, serialization and controls |

No native source/build candidate was detected in those three pinned source archives by the stated extension/build-name scan. That is not certification of their external/nested dependencies.

### Clockwork

- Build properties pin VS `2.4.11+076dd115af`, Core `1.1.0+cf208d8b56`, Create Forge `6.0.7-281` and Kelvin `0.5.1+03469006fc`; Forge 47.4.2.
- Published/built metadata requires Kelvin **>=0.5.2**, Create >=6.0.7, VS >=2.4.8 and Architectury >=9.1.12. **Compile pins and runtime minimums are not the same thing.** The inspected Kelvin build-pin source `03469006fc87b0f17d38aebc2dcbdd598d076e3f` itself has older VS/Core/Forge pins. The official Kelvin 0.5.2 catalog pin must be reconciled against the complete chosen runtime set.
- `content/forces/BalloonController.kt` calls `applyWorldForce`/`applyWorldTorque`; `EncasedFanController.kt` calls `applyModelForce`; propeller/bearing/gimbal code uses physics listeners and internal joint APIs. Validate local/model/world coordinate transforms, force application points, inertia, timestep and attachment lifecycle.
- Some imports target `core.impl.shadow.*` names, not just stable public interfaces. A binary-compatible-looking VS version string is not enough: static symbol linkage and runtime addon behavior must be tested against the exact Core artifact.
- Desktop surfaces: AWT `Point` in gyro source; GL11/GL30 scanner renderers; GLFW input; OS/CPU assumptions in `platform/NativePlatform.java`. That class marks non-x64 Linux unsupported. However, a scan of pinned Java/Kotlin source found **no external caller of its platform-check methods** beyond the platform definitions/implementations. It is a risk to trace, not justification to remove or flip a check blindly.
- Existing preparation patches remove the gyro's AWT dependency and make Architectury a **required external dependency**, not an embedded unnotified library. The gyro getter/setter JVM type changes, so external addon ABI remains unverified. Those patches do not port physics or rendering.

### Trackwork

- Source pins VS **2.4.6**, Core **`1.1.0+a5203f1d01`**, Create **6.0.8-289**, Forge development 47.2.0; the existing rebuild explicitly uses Forge 47.4.2.
- `tracks/forces/PhysicsTrackController.java` and `SimpleWheelController.java` apply forces/torques and use raycasts/kinematics; `PhysEntityTrackController.java` depends on implementation-level physics ships and concurrent update queues. Physics-entity blocks depend on internal joints and collision shapes.
- Preserve raycast hit frames, ground contacts/friction, wheel spin/torque, suspension damping, tracked-body joint identities and creation/removal ordering. NaN filtering alone does not prove physically correct force magnitudes or stable callbacks.
- No direct desktop API match was found by the narrow source scan; this does not validate Create/Flywheel rendering, mixin targets or native engine behavior. Audit API drift from its older Core pin before assuming it runs with 2.4.11.
- Complete rebuilt JAR distribution still has the ARR asset boundary. Do not present official 1.2.3 as the built 1.2.4 source variant.

### Eureka

- Source tag 1.6.4 pins VS **2.4.10+48c1fbdda1**, Core **`1.1.0+1d4a7373e9`**, Forge 1.20.1-47.4.2 and Kotlin for Forge 4.11.0. Tag properties still say Eureka 1.6.3; preparation versions explicitly distinguish the tag build.
- `ship/EurekaShipControl.kt` uses both server-tick and physics-tick listeners and applies balloon/control forces and torque. Helm/block entities use ship assembly, attachment and persistence APIs.
- Test helm steering, buoyancy/balloons, banking/stabilization, anchors, chunk unload/reload, disassembly, player seating and server/client interpolation. Preserve attachment serialization keys and IDs.
- No direct desktop API match in the scan is only a screening result. Eureka is a good **first gameplay integration candidate**, not an Android-certified module.

### Shared integration requirement

Resolve **one exact VS/Core/API/adapter/Java/Kotlin/JOML runtime graph** and compare all referenced fields/methods/descriptors before changing dependency pins. Recompile addons only with reviewed source changes when required; do not widen a range to suppress an incompatibility. Current addon builds used different upstream Core pins and have not demonstrated mutual runtime compatibility. Include Create/Flywheel/Ponder, Architectury and Kelvin in the actual dependency closure, plus loader-provided Kotlin/serialization and every bundled JAR.

## 8. Minimum proposed BLauncher changes — after native feasibility passes

Do **not** change the existing installation or ship preset now. Proposed future changes are tightly scoped:

1. Add a separately owned, opt-in **new experimental Android-physics instance**, with a new ownership/profile identifier. Do not repurpose the Create-only instance or migrate user worlds automatically.
2. Introduce a versioned native artifact manifest: canonical library/JNI ABI identity, target API/ABI, hashes, exact source and dependency pins, build-tool provenance, runtime/page-size support, licences and test-evidence references. An `android=true` field is not authority; verify the hash/provenance and real ELF data.
3. Extend **rather than bypass** `WowNativeCompatibility`: parse actual ELF headers/dynamic dependencies/versioned imports and check the dependency closure. Its present byte-string Android marker is a preflight heuristic, not attestation. Its family grouping distinguishes names such as `KrunchJni64` and `KrunchJniarm64`; a future Android variant needs an explicit validated canonical identity/packaging policy, not another unrelated ARM64 library that happens to pass a family test.
4. Expand nested-archive/metadata coverage deliberately. `WowJarValidator` currently inspects Forge metadata and JARs under `META-INF/jarjar/`, while native scanning walks nested JARs more generally. Test actual Loom/Forge resource paths and provider containers. Do not silently skip an unrecognized nested payload.
5. Add a controlled **Java 17 child-process preflight** for the verified candidate in an isolated workspace: native loading, real world creation/step/destruction, explicit non-dummy backend status, timeout/crash handling and structured result. Do not run the physics engine inside the UI ART VM or trust a library-presence marker.
6. Retain API 30+/ARM64/Java 17 checks, closed-game requirement, download hashes, archive limits, path/symlink safety, ownership checks and all transactional protections. Validate before activation; failed checks leave the old instance untouched.
7. Keep diagnostics local/offline-capable: precise failed dependency/symbol/backend stage, no provider keys/account data, optional user-reviewed export. Offline activation may use previously verified cached inputs, not skip checks or require a server to approve local gameplay.

Current `WowTransaction` stages downloads, validates dependency ranges/native compatibility and atomically moves a complete mods directory only into a clean owned workspace. Keep that design. A future installation receipt is not proof a later game startup succeeds; use separate staged/installed/runtime-verified states, and gate future launches of a failed experimental candidate without deleting worlds.

## 9. Valdroid, collaboration and alternative routes

### Investigate Valdroid without assuming its mechanism

The concrete lead is the VS contributor's [comment 5959584530](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/issues/1978#issuecomment-5959584530), followed by [comment 6104779120](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/issues/1978#issuecomment-6104779120). Both refer to the CurseForge Minecraft project, **not** similarly named GitHub Valheim/Valgrind applications. GitHub name searches returned unrelated projects; do not download those as substitutes.

Next obtain the project's official source/issue URL, author, supported VS/MC/loader versions, licence, native provenance and mechanism. It could be a genuine Android engine, a loader patch, a server-only arrangement, a shim or something else; this investigation did not establish which. Request its exact source/patch/build instructions and test evidence. If only an authorized binary is provided, its Android ELF/JNI/runtime test and legal redistribution checks still apply. A source-reproducibility milestone must be labelled blocked if source remains unavailable.

The metadata probe did **not** evade the CurseForge 403, use an API credential, scrape private material or execute third-party setup instructions. A public-project link and a contributor recommendation are leads, not completion evidence.

### Upstream collaboration

The saved [enquiry draft](../third_party/valkyrien-android/UPSTREAM-REQUEST.md) remains **unsent**. Ask for a matching native/Core source-access arrangement or upstream-owned Android target, exact engine SDK/fork and JNI ABI, current Android work including Valdroid, licences, and regression fixtures. Source access need not imply permission to publish private source; agree the patch/build/distribution boundaries explicitly. No issue/email, private access, paid agreement or licence acceptance is made by this report.

### Alternatives, not disguised completion

- **Remote desktop/server physics:** upstream says an Android client may join a non-Android VS server. This is a potentially useful separate feasibility experiment, but is not local/offline singleplayer physics. Trace whether the actual client classpath initializes native code and test the exact addon set before proposing a separate client-only policy. Do not globally disable the existing native gate based on a comment.
- **Linux/glibc container or shim:** may run a desktop server on some devices, but is not an NDK/Bionic API-30 client port. Root/chroot requirements, JVM/process isolation, resource cost and app distribution make it outside this plan.
- **New Jolt/PhysX adapter implementation:** technically possible as a separate authorized project, but reproducing the JNI/voxel/constraint/serialization semantics and physics behavior could be a substantial engine project. It is not the minimum port and is not advertised as preserving Krunch calculations without comparison evidence.

## 10. Recommendation and completion criteria

Proceed with the **read-only/source-access and independent validation milestones** now; authorize native/integration modifications separately only after evidence gates. Do not promise a successful port, source-access date, FPS target or device battery/thermal outcome.

A releasable Android physics result needs all of the following, not just one compiled `.so`:

- Source/rights and exact engine/dependency provenance sufficient for the chosen distribution route.
- Real API-30 arm64-v8a NDK build with resolved Bionic/C++ closure and supported page sizes.
- Complete required JNI/Java 17 ABI and lifecycle tests in the actual game process.
- Non-dummy physics initialization and physics regression results against the approved baseline.
- Forge 47.4.2, addon/API/serialization and rendering integration tests.
- Automated Android tests **and separately labelled actual-phone gameplay/stability evidence**.
- Isolated, transactional BLauncher integration retaining all protections and existing installations.

**Present outcome:** a credible conditional implementation path exists; a complete port is not proven. The missing matching native implementation/build graph remains the principal local-build gate, while Valdroid and explicit upstream Android feasibility statements provide concrete leads to pursue rather than grounds to abandon the task.

## 11. Validation of this investigation

Nineteen offline fixture tests passed: seven static VS inspector/transport tests, seven addon build/packaging policy tests, two official download selection tests and three read-only feasibility-tool boundaries. Existing wow!, Rust-stage preservation and no-Google feature verifiers passed. The new read-only addon source inventory was rerun and reproduced the reported source/integration-file counts. These validate the tooling and existing safety wiring, **not** Android gameplay or a physics build. This investigation produced documentation and read-only audit tooling only; working installations, APKs, mods and worlds were not modified.
