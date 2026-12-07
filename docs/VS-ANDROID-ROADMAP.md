# BLauncher Android physics implementation roadmap

**Target fixed:** Android 11+ / API 30, arm64-v8a, Minecraft 1.20.1, Forge **47.4.2**, Android OpenJDK **17**.  
**Plan status:** proposal before risky modifications. No production native/launcher patch, installation migration or release is authorized or implied by this document.  
**Basis:** [technical feasibility report](VS-ANDROID-FEASIBILITY.md), [structured evidence](VS-ANDROID-FEASIBILITY-EVIDENCE.json).

**App feature update:** the user later requested removal of wow! automatic setup; see [removal and preservation details](WOW-REMOVAL.md). The app installer and its feature-specific native preflight are no longer shipped. Standalone audits/contracts remain; this roadmap does not imply a replacement activation path or completed Android port.

## 1. Workstreams and decision gates

```text
M0 evidence baseline (done)
  +--> M1 Java/API/JNI contract harness and exact runtime graph (proposed; public inputs)
  +--> M2 matching source/rights + Valdroid/upstream provenance (pending; external access)
  +--> S1 independent NDK/physics-SDK capability experiment (optional; public inputs)

M1 + M2 pass
  --> M3 real Android Krunch/native dependency build
  --> M4 JNI + real engine harness in Android Java 17
  --> M5 Core + VS backend integration, non-dummy headless physics
  --> M6 Forge 47.4.2 integrated-client baseline / rendering
  --> M7 Eureka, Clockwork/Create/Kelvin, Trackwork integration
  --> M8 isolated BLauncher integration and strengthened safety gates
  --> M9 automated Android matrix + separate actual-phone validation
  --> M10 reproducibility, licensing and release review
```

Work on public contracts, NDK tooling, dependency inventories and test specifications does **not** have to stop while source access is pending. M3 cannot truthfully claim to build the genuine matching engine without its implementation/build inputs. A source-complete upstream Android target may satisfy some build work, but still must pass the runtime/integration gates.

**Valdroid decision:** if it provides authorized matching Android source, assess and incorporate its real build/patch path in M2–M4. If it provides only an authorized binary, label source-reproducibility unverified and maintain a distinct upstream-binary evaluation route; do not claim an independently reproducible Krunch port. If it uses glibc/shims, incompatible versions or disabled physics, it does not satisfy this plan.

## 2. Milestones with buildable outputs and pass/fail criteria

### M0 — Freeze the evidence and protect installations

**Status: completed for the available audit scope.**

Inputs: exact VS source/artifact pins, current BLauncher branch, earlier NDK audit and real addon build reports.

Outputs already committed:

- `docs/VS-ANDROID-AUDIT.json`: real dependency/JNI/ELF observations.
- `docs/VS-ANDROID-FEASIBILITY-EVIDENCE.json`: fresh source/interface scan, public statements, independent physics SDK source leads, Valdroid metadata result and launcher-file identities.
- Main feasibility report and this roadmap, with unknowns explicit.

Checks: exact source/native identities recorded, no release flag true, no app/runtime/install files changed in this investigation. Preserve Create-only behavior and the existing APK. No test opens an existing user's world.

**Exit:** reviewers can distinguish observed desktop binaries, actual addon compilations, proposed work and missing source. “Upstream won't prioritize it” is not accepted as a technical impossibility conclusion.

### M1 — Compile-time contracts, runtime graph and reference tests

**Status: partially started.** [VS-JNI-CONTRACT.json](VS-JNI-CONTRACT.json) now freezes 141 audited JNI descriptors/names with 11 unresolved static name matches; the exporter/negative tests run without native execution. The Java execution harness, full addon linkage and complete runtime graph below are **not completed**. See [fresh rebuilt-JAR verification](REBUILT-JAR-VERIFICATION.md). Remaining work can start with public/binary inputs before native source access.

Buildable outputs:

1. A Java 17 contract-test JAR containing the real physics API/adapter types and a descriptor/ABI inventory. **Not a replacement mod or physics library.**
2. A static addon-linkage report checking every referenced Core/API/implementation class, field and method descriptor against the exact selected runtime artifacts. Include inherited/default/bridge methods and shaded/obfuscated references; do not just compare version numbers.
3. An exact resolved runtime lock/SBOM for Forge 47.4.2, VS/Core, adapter/API, Create/Flywheel/Ponder, Clockwork, Eureka, Trackwork, Architectury, Kelvin and Kotlin. Record nested jars and actual Gradle resolution, not unspecified POM versions.
4. Reference fixtures and expected output formats for body pose/velocity, shapes/voxels, mass/inertia, forces/torques, raycasts, joints, serialization and lifecycle. Get or generate desktop reference results only in an authorized disposable test environment.

Implementation scope:

- Reuse the existing class/JNI parser; resolve the 11 statically unmatched native declarations and identify which methods the selected game/addons actually use. Lack of a direct export is a question to resolve, not permission to stub it.
- Generate authoritative JNI headers/contracts from matching binding source (e.g. `javac -h` for actual Java declarations; reviewed descriptor generation for Kotlin-generated native methods).
- Treat direct-buffer size/offset/packing and native handle width as part of the ABI.
- Inventory ClassLoader and Core initialization order, native load path, dummy backend path and shader/render integrations without enabling them in production.
- Audit Kelvin 0.5.1 build-pin versus >=0.5.2 runtime requirement and older Trackwork/Eureka Core pins.

**Pass:** contract harness compiles for Java 17; required symbol/descriptor discrepancies are zero or explicitly reviewed blockers; runtime graph has no unresolved versions, duplicate providers or silently relaxed ranges. Reference tolerances and scenarios are fixed **before** evaluating an Android implementation.

**Fail/hold:** impl/obfuscated API references cannot be reconciled, required source/licence missing for an intended modification, or native layouts unknown. Publish the exact failing API/dependency rather than broadening metadata.

### M2 — Obtain the matching source/rights or verified upstream Android target

**Status: pending. Not a build success milestone.**

Inputs: exact ARM64 native hash, adapter/Core pins and the unsent upstream enquiry.

Required work:

- Investigate the official Minecraft Valdroid project, not unrelated GitHub namesakes. Obtain its official author/source URL, mechanism, loader/MC/VS versions, Android API/ABI targets, licences and native hashes/build provenance. The public page 403 is a retrieval limitation, not a reason to infer the mechanism.
- Ask VS/native maintainers for the exact Krunch/JNI source/build revision and PhysX/other dependency forks, source access or an upstream-owned Android build arrangement, regression data and legal distribution boundaries.
- Request matching Core impl/util source or the minimum supported upstream integration/build/debug path. Keep private material outside the public repo if access terms require that; do not promise public disclosure of restricted code.
- Resolve wrapper licence metadata discrepancy, native dependency notices/source obligations and Trackwork asset permission independently. Permission to distribute a Java wrapper does not identify native implementation source.

Outputs: documented authorized source manifest, source/dependency hashes, build entry points, required private/public handling and permission record. Alternatively, a distinct verified-upstream-binary evaluation manifest that explicitly does **not** satisfy source-reproducibility.

**Pass for a genuine local source port:** matching implementation + reproducible build inputs + rights sufficient for the intended Android work. **Do not mark this gate passed** on the basis of API/wrapper source, a source-less `.so`, a public comment, a glibc container or an unrelated physics SDK.

**If unavailable:** keep the actual source-port gate pending; continue M1/S1 and public collaboration. Remote-server physics may be investigated as a separate, accurately labelled feature, not used to claim offline singleplayer completion.

### S1 — Independent NDK/physics-SDK capability experiment (parallel, optional)

**Status: proposed; no source/NDK build executed for this report.**

Purpose: retire toolchain/Android platform risks without pretending that a toy library is Krunch.

Buildable outputs:

- A clearly named `android-ndk-probe` library/harness using our own code, packaged only in a dedicated test app/Java process. It must never be named `KrunchJni`, copied into VS or accepted by the wow! physics gate.
- If useful, an authorized public **PhysX SDK** CPU-only Android unit-test build from a selected source revision, or Jolt's real Android unit-test target. Record exact source licences and toolchain changes. Public PhysX 4.1's legacy ARM64/API-19 preset requires modernization; it is not a ready API-30 command.

Tests: NDK compile/link for API 30 arm64-v8a; a real Android 17 JVM JNI load; direct-buffer alignment/thread callback tests; 4/16-KiB mapping tests where devices exist; CPU physics SDK tests on disposable devices. Emulation is labelled separately.

**Pass:** this specific probe/SDK works under its stated configuration. **It proves neither Krunch ABI compatibility nor ship physics.** Its artifacts never enter a game instance.

### M3 — Build the real Android native engine and its dependency closure

**Status: blocked on M2; not implemented.**

Buildable outputs:

- Actual native engine/JNI sources compiled to a distinct Android arm64-v8a artifact, with the correct library identity expected by the approved bindings.
- All required Android native dependencies, build logs, compiler/NDK/CMake versions, SBOM/licences, source patches, link maps and hashes.
- Native unit/physics SDK tests and host baseline results from the **same** engine source/revision.

Build design (not a command for nonexistent source):

```text
configure the AUTHORIZED engine's real CMake/other build entry point
  NDK: pinned, initially evaluate 27.2.12479018
  toolchain: NDK Android Clang
  ABI: arm64-v8a
  API: android-30
  C++ standard/defines/RTTI/exceptions: inherited and reviewed from matching source
  SIMD/FP: conservative approved baseline, no speculative fast-math
  runtime: explicitly chosen compatible libc++ strategy
  page size: flexible-page-size build plus verified ELF/packaging alignment
build real engine + actual dependency modules + real JNI bridge
run engine unit tests / collect non-Android baseline
```

There is deliberately no fake `cmake -S third_party/krunch` command: that build root has not been obtained. Once M2 supplies it, commit a real reproducible wrapper that fails on wrong source hashes and does not fetch unpinned binaries.

Static verification using the existing NDK tool family:

```sh
llvm-readelf -h -l -d --dyn-syms --version-info path/to/real-android-library.so
llvm-nm --dynamic --defined-only path/to/real-android-library.so
```

These commands inspect a **future real output**; none was built in this investigation. Archive the full output, not just a green marker.

**Pass:** ELF64 AArch64, supported Android API imports, no glibc/GNU loader closure, no unresolved unintended imports, coherent C++ runtime, valid loader/page-size/stack protections, required JNI symbols/registration verified and source provenance complete. Recurse through every required native dependency and optional runtime load selected for the backend.

**Fail:** loading desktop libraries to satisfy names, editing SONAME strings, replacing the engine with S1, or merely inserting Android note strings. A passing static screen still does not pass M4.

### M4 — Execute genuine JNI/physics in Android OpenJDK 17

**Status: not run; depends on M3 and M1 contracts.**

Buildable outputs: a real Java 17 physics harness JAR, checked engine payload and a small isolated test application/runner that launches the same Java runtime model as BLauncher. This is not an ART-only demo.

Tests:

- Correct process ABI, VM identity, classloader and actual native mappings recorded. Use `-Xcheck:jni` where supported; native debug symbols/sanitizer builds on suitable test devices, not a claim all sanitizers work on all phones.
- Native load and API initialization; allocate/create scene, real shape/body, step simulation, observe pose change under gravity, destroy everything, repeat.
- Required JNI signature/registration paths; direct-buffer address/capacity/lifetime; struct layout and 64-bit handle round-trip.
- Callback attach/detach on worker threads, GC pressure, local/global references, shutdown/restart and duplicate-load handling.
- Deliberate failures: wrong ABI/API, missing dependent `.so`, corrupt hash, read-only/noexec/unsupported mapping path, invalid library selection and worker initialization failure. No automatic dummy fallback is accepted as real physics.

**Pass:** harness actually steps the genuine engine with expected results; errors fail closed without corrupting the runner/instance. Required native calls are covered, not just one exported function. Record real crash/log evidence and required calls not yet covered.

### M5 — Integrate Core/VS with a real non-dummy backend

**Status: not run; depends on M4.**

Buildable outputs: exact Core/VS JVM integration build and an **experimental Android-specific VS Forge JAR**, with original API behavior and attribution preserved. Build the real wrapper tasks (e.g. the audited wrapper's `:forge:remapJar` with its pinned Gradle/JDK), using the verified engine/dependency graph rather than unchanged desktop artifacts.

Work:

- Determine whether Core binaries can remain byte-identical or require an authorized source patch. Avoid unnecessary changes to the simulation API/serialization.
- Integrate deterministic Android resource selection, extraction/load policy and meaningful error propagation inside the actual MC Java 17 process.
- Preserve `KrunchSupport` and pipeline dummy-physics detection. A true flag cannot substitute for a real initialized scene, collision response and force integration.
- Remove desktop native resources from the **Android-specific output**, or package variants only under an explicit validated policy. Do not leave ambiguous platform-family selection to a filename heuristic.

**Pass:** Core initializes the expected real backend, VS calls it through the actual API and real bodies collide/move. A configuration label such as `KRUNCH_PHYSX`/`KRUNCH_JOLT` is not proof the backend is linked or running. Test save/reload and failure behavior before proceeding.

### M6 — Forge 47.4.2 baseline and renderer/input/audio integration

**Status: not run; depends on M5.**

Buildable outputs: isolated Forge test profile, launch logs, dependency manifest and automated disposable-world scenarios.

Sequence:

1. Java/Forge startup without addons; verify mixin targets and classpath.
2. Minimal VS world on the target runtime; prove integrated-server physics, not just a title screen.
3. Client rendering/interpolation of moving and rotating ships, block interaction/collision, sound and input through the selected BLauncher Android renderer.
4. Create-only/render baseline kept separate, then Create 6.0.8 + required Flywheel/Ponder support in the test profile. Existing `flywheel:off` configuration is a compatibility experiment, not proof every Clockwork/VS renderer supports it.

**Pass:** no required mixin/class-loading/linker error, visible correct ship transforms and collision, no hidden missing backend, and reproducible world open/save/close on a disposable profile. Remote desktop/server success is labelled separately from local integrated-server success.

### M7 — Addons, one at a time, then combined

**Status: source compilation exists; Android integration not run.**

Buildable outputs: runtime-aligned addon JARs where source changes are actually needed, regression fixtures and per-addon/combined results. Do not republish restricted Trackwork assets without permission.

Order:

1. **Eureka** with verified VS baseline: helm assembly/disassembly, balloon lift and controls, anchors/seats, world/ship-space transforms, NBT attachments, unload/reload.
2. **Clockwork + Create + Kelvin:** gyro Java-base-only behavior, propellers/fans/lift, bearings/gimbals/joints, gas/balloon interactions, collisions and client visuals; test version/API drift and the existing gyro-property ABI change. Required external Architectury remains required.
3. **Trackwork:** raycasts, friction/contact, wheel torque, track/body joints, spring/damper response, moving-platform interaction, chunk transitions and controller queue lifecycle. Resolve its older impl/internal API references against the selected Core.
4. All combined: cross-addon constraints/forces, save/load, reconnect, destruction and large-ship stress scenarios.

**Pass:** no symbol/mixin/dependency workaround, no missing physics path, expected physical response/serialization and stable lifecycle for each phase and the combined configuration. Compiled class-major/AWT scans alone do not pass this milestone.

### M8 — BLauncher integration, without touching working profiles

**Status: proposed only. Depends on genuine runtime evidence.**

Buildable outputs: reviewed launcher patches, JVM/Kotlin tests, a **new opt-in experimental test APK/profile**, separate artifact manifest/cache and user-readable diagnostics. Never replace the current working APK as a side effect of a mod audit.

Patch boundaries:

- `WowPreset` / `WowGameSetup`: new owned experimental instance key; explicit target version/API/ABI; no silent conversion/fallback.
- `WowCatalog` / `WowJarValidator`: immutable verified candidate graph, exact dependency ranges/providers, nested archive paths and payload identities. No source-build suffix or version-range widening can override actual incompatibility.
- `WowNativeCompatibility`: structured ELF/dependency validation, source/build hash linkage and correct canonical library identity; no marker-only Android approval. Test that an unrelated Android ARM64 `.so` cannot satisfy the Krunch requirement.
- `WowInstaller` / `WowTransaction`: retain closed-game, API/Java/ABI, ownership, symlink/path, byte/archive budgets, hashes and atomic commit checks. Candidate runtime preflight happens in a separate test workspace before making it selectable for the experimental profile.
- Runtime launch state: distinguish downloaded/staged, validated, installed, runtime-verified and rejected. A successful install receipt does not certify future startup. Never delete user data after a failed run.

**Pass:** positive end-to-end tests and negative tests for corrupted/truncated/downloaded desktop/unrelated binary, missing C++ runtime, failed JNI preflight, cancellation/crash, existing nonempty mods directory, symlink escape, concurrent install and offline cached operation. Every failure leaves the existing instance/working APK unchanged.

### M9 — Automated Android matrix and separate physical-device acceptance

**Status: not run.**

Minimum matrix proposal:

| Environment | Purpose | Evidence label |
| --- | --- | --- |
| Desktop host running matching authorized engine | Reference fixtures, source tests, numerical comparison | Host/reference only |
| ARM64 Android emulator, if available | API-30/API-newer startup, JNI/lifecycle and controllable faults | Emulated Android, not phone gameplay |
| ARM64 Android 11 / API 30 device | Minimum-OS JNI/linker/Forge/physics behavior | Physical device |
| Newer ARM64 device with 16-KiB pages, if supported hardware available | Actual native mapping/dependency closure/page-size behavior | Physical device, measured page size |
| HONOR NLA-NX1 Android 16 | User's target hardware, graphics driver, memory/thermal/gameplay acceptance | Actual target phone |

Do not assume Android 16 means 16-KiB pages or that a newer API proves API-30 support. Record OS/API, process ABI, page size, Java build/hash, renderer/driver, RAM allocation, artifact hashes, device model and exact test steps.

**Acceptance:** all mandatory functional tests pass on their applicable environments; no native crash, unbounded memory growth, corrupted save or lost instance data. Performance/memory/stability budgets are declared against baseline measurements before claiming a pass. A test not run is **NOT RUN**, not a pass inferred from another device.

### M10 — Reproducibility, licensing and release review

**Status: not ready.**

Buildable outputs: real Android VS JAR, real matching Krunch `.so` and native dependencies, authorized source/patches, reproducible scripts/lockfiles, SBOM/licences/notices, SHA-256/SHA-512, automated and phone test results, installation/rollback instructions and an Android compatibility report.

Require a clean rebuild from permitted inputs, hash/provenance verification, source-obligation review and testing of the exact release artifacts, not only a debug precursor. Source-restricted upstream-binary route must state its limitations honestly. Debug and release artifacts remain distinguishable. Publish a new experimental release only after review, not a claim of universal Android support.

## 3. Physics regression and stability test specification

These are **proposed tests**, not results already achieved.

| Area | Required scenarios / observations |
| --- | --- |
| Shape/voxel geometry | Box/sphere/voxel/compound shape creation, collision cooking, empty/large inputs, bounds and transforms; no dummy shapes. |
| Movement/forces | Free fall, constant force/torque, off-centre force, model/world force equivalence, mass/inertia scaling, impulses, damping, stationary equilibrium. Check units, handedness, quaternion normalization and application point. |
| Collision | Ship–terrain and ship–ship contacts, rotating bodies, friction/restitution, stacks, high angular speed, CCD if used by baseline, edge/compound contacts. |
| Constraints | Bearings/hinges/D6/fixed/distance/spherical joints actually required by the chosen addons; limits, motors, breakage and object removal. No unsupported joint silently ignored. |
| Fluid/aerodynamics | Eureka balloon/control response, Clockwork fan/propeller/balloon/gas forces; preserve baseline calculations and timestep dependence. |
| Persistence/network | Save/reload with attachments/joints, chunk/dimension lifecycle, reconnect, ship IDs, interpolation, player seating and interactions. No test on an irreplaceable world. |
| JNI/lifecycle | Repeated world creation/destruction, buffer lifetime/GC, native-thread callbacks, failed init/shutdown and memory ownership. |
| Load/stability | Increasing bodies/voxels/constraints; world open/close loops; pause/resume/screen-off where supported; process kill/restart; sustained play and thermal throttling. |

Reference strategy: prefer a matching AArch64 desktop engine baseline when available, plus known analytic cases and upstream fixtures. Cross-CPU SIMD/FP solvers may not be bit-identical; agree domain-specific position/rotation/contact/force tolerances before comparison. Do not widen tolerances after a failure to make a port look correct, and do not call a different solver “the same calculations” merely because a ship moves.

Memory evidence: Java heap, native allocations/PSS/RSS where available, native handle/body/shape/joint counts, direct-buffer counts, per-world release and long-run trends. Predeclare repeat counts and a plateau/baseline policy; finite-duration stability does not prove absence of every leak. Suggested pilot scenarios can use 100 create/step/destroy cycles and a 30-minute soak, followed by longer device sessions; these are starting test parameters, **not measurements or guaranteed sufficiency**.

Performance evidence: simulation step distributions, backlog/jitter, render frame times, memory, temperature/throttling and workload size. Keep solver correctness/iterations/timestep fixed for the comparison. No 900-FPS or battery-health guarantee; do not substitute a target setting for measured results.

## 4. Practical next work package

Before changing a game/native implementation:

1. Review this report and its evidence; keep existing ship activation blocked.
2. Resolve M2 contacts/Valdroid source/provenance questions. The draft is unsent; posting it or accepting a licence requires explicit review, not a hidden action.
3. Implement M1's Java/descriptor/static-linkage harness and reference fixture format in isolated tooling. This is buildable with available binaries and does not need a fake engine.
4. If useful, authorize S1 with a clearly separate name and target test app. Never feed that library to the actual wow! native validator as Krunch.
5. Review exact native source/build inputs before committing a compiler or platform patch. Produce an updated risk estimate at that point.

### Planning estimates, not deadlines

Source-access/licence negotiation has **no credible fixed duration**. With matching complete source, build inputs and cooperation available, a planning envelope for one or two experienced native/JNI + Forge engineers is several months, not an overnight JAR edit: roughly 1–3 person-weeks for contract/build baseline work, several additional weeks for the engine/ABI port, and potentially substantially longer for renderer/addon/serialization/device stability. Unknown proprietary glue, a required solver change or missing reference tests can expand that significantly. These are budgeting assumptions, not successful builds, promises or an automatic schedule.

### Stop/continue rules

- Continue public evidence, contract and collaboration work even if upstream does not prioritize mobile.
- Stop **activation/public compatibility claims** on any unknown source identity, incompatible licence, glibc dependency, fake/mismatched JNI payload, dummy backend, failing physics/serialization test or unsafe installation behavior.
- A blocked dependency creates a precisely scoped pending milestone, not a reason to delete working files, remove checks or pretend the whole project succeeded.
- If no authorized matching native source/Android implementation can be obtained, explicitly report that the genuine source-port route remains blocked. Discuss a remote-server mode or independent new backend only as separate scopes with their own consent and acceptance criteria.

## 5. Reproducing the current non-risky investigation

Offline tests and current safeguards:

```sh
python3 -m unittest discover -s .github/scripts -p test_vs_binary_inspection.py -v
python3 -m unittest discover -s .github/scripts -p test_mod_source_builds.py -v
python3 -m unittest discover -s .github/scripts -p test_official_mod_downloads.py -v
python3 -m unittest discover -s .github/scripts -p test_vs_feasibility_tools.py -v
python3 .github/scripts/verify_no_wow.py
python3 .github/scripts/verify_rust_migration.py
python3 .github/scripts/verify_no_google_login.py
```

Read pinned public addon sources without compiling/executing them (requires public GitHub/codeload access; choose a new output path):

```sh
python3 .github/scripts/audit_vs_addon_requirements.py --output artifacts/addon-interface-audit.json
```

Credential-free public Valdroid metadata probe, through the existing registered workflow:

```sh
gh workflow run mod-source-rebuild.yml --ref arena/3d10ec35-blauncher -f mod=feasibility-leads
```

The metadata-only job is isolated from source-build jobs and intentionally uses no provider/API secret. HTTP 403/404/search-empty are recorded observations, not successful port validation. The earlier full VS ELF/Maven audit workflow remains available separately. None of these commands installs mods or changes existing game instances.
