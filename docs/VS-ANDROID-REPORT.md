# Valkyrien Skies Android 11+ port — blocked source audit report

**Follow-up:** the [technical feasibility investigation](VS-ANDROID-FEASIBILITY.md) and [implementation roadmap](VS-ANDROID-ROADMAP.md) extend this historical audit with fresh source/API review, upstream Android/Valdroid leads, an NDK adaptation proposal and gated milestones. They do not claim the port is impossible or completed.

## Outcome

**A genuine Android port could not be built: the matching native physics implementation/build source and complete Core implementation source were not located in the reviewed public materials. No Android-compatible VS JAR or Krunch `.so` was produced.**

The available source, published Java bindings and actual native payload were audited instead. No compatibility bypass, fake Android marker, unrelated native substitution, glibc shim, incomplete activation, APK overwrite or Android-compatible release was made.

Target: Android 11+ / API 30, arm64-v8a, Minecraft 1.20.1, Forge 47.4.2, Android Java 17. Target device supplied by the user: HONOR NLA-NX1, Android 16, ARM64. No phone is attached to this environment.

## Required final status, separated by stage

| Stage | Actual status |
| --- | --- |
| Source audit | Available pinned VS tree and published Core/physics source classifiers inventoried; Java JNI interfaces and native payload traced. **Full engine audit blocked by missing native implementation and missing Core impl/util source classifiers.** |
| Android native port | **Not implemented.** No source-complete engine exists in the reviewed checkout to port while preserving physics behavior. |
| Krunch build | **Not built for Android.** Only the existing desktop payload was inspected. |
| Valkyrien Skies build | **No Android VS build produced.** Recompiling the wrapper against the unchanged desktop engine would not satisfy this task, so it is not presented as a port. |
| JNI verification | **Static inspection only.** 141 Java native declarations and 131 defined JNI-name exports in each Linux ELF observed. Runtime loading, dynamic registration, signatures/calling conventions and engine initialization remain unverified. |
| Forge integration | **Not performed with an Android VS build.** No verified payload exists. wow! safeguards and existing instances/worlds are untouched. |
| Actual Android device testing | **Not performed.** No phone gameplay, startup, ship simulation, collision/movement, memory or stability test is claimed. |

## Exact source and component identity

Source: [ValkyrienSkies/Valkyrien-Skies-2 release/2.4.11](https://github.com/ValkyrienSkies/Valkyrien-Skies-2/tree/9a09dd2609d482948f261a02c8103c1ba44ba5c1), commit `9a09dd2609d482948f261a02c8103c1ba44ba5c1`.

- All 838 available checkout files were inventoried; relevant source/build files scanned for native/platform/dependency assumptions. The exact Git tree has **no submodule gitlinks** and `.gitmodules` is empty. There are no native C/C++/Rust/Zig/Go/assembly build/source candidates in that tree.
- `settings.gradle` optionally substitutes an external `./vs-core` checkout. That implementation is not part of this release tree; it is normally fetched as Maven artifacts.
- Source pins: Core `1.1.0+cf208d8b56`, `physics_api_krunch:1.0.0+69647b99c1`, `physics_api:1.0.0+e0c015f294`.
- The property named `krunch_version` selects **physics_api_krunch**. It must not be misreported as a confirmed independent C++ engine Git revision. The engine's own source revision/compiler/build inputs are not established by the public POMs; their SCM/project URL fields are empty.
- The official wow! artifact is independently pinned: Modrinth project `V5ujR2yw`, version `pOkdwuUh`, `valkyrienskies-120-2.4.11.jar`, SHA-512 `6a0d959ed4bf76f08dcad0e6a360bda842d85386a05f510069eafbcc6b46b4216cdcfd9e377f82e4266b0f07e6b74118d8382af0bafcbdd65712f8a92f16e146`.
- All **five** native payload hashes in that VS JAR match the corresponding native resources in Maven `org.valkyrienskies:physics_api_krunch:1.0.0+69647b99c1`. This establishes the checked binary payload relationship, not the unavailable C++ source commit.

The full component/source/class inventories, dependency declarations, licence metadata observations, class descriptors, JNI names, ELF dependency/symbol observations and hashes are saved in [VS-ANDROID-AUDIT.json](VS-ANDROID-AUDIT.json).

## Exact missing components

1. **Native Krunch physics implementation and JNI implementation/build inputs** corresponding to the libraries bundled in `physics_api_krunch:1.0.0+69647b99c1`, particularly ARM64 `libKrunchJniarm64.so`, SHA-256 `02e49e0e679445803b14d1291c51194438b2a45e04e3c2fcab760186dad2bbbb`. Its published source classifier contains 37 JVM source files and native declarations, **not native engine implementation/build source**. No native-source entries or embedded source archives were found there.
2. Matching `org.valkyrienskies.core:impl:1.1.0+cf208d8b56` implementation source and `util` source. Their POMs are reachable, but `-sources.jar` requests returned **404**. API (97 JVM files) and internal interfaces (65 files) are available; interfaces alone cannot reconstruct the complete implementation.
3. A source-complete native dependency/licensing/build manifest. C++ language standard, native dependency source versions, engine build configuration and rights to modify/distribute them cannot be inferred from a wrapper licence or ELF CPU value.

These observations do not prove the sources do not exist elsewhere or establish that every component is proprietary. They identify what was unavailable in the exact public source/artifact paths inspected.

## Actual ELF and JNI findings

Inspection used Android NDK **27.2.12479018** `llvm-readelf` on the real SHA-512-verified release payload. It never loaded the libraries.

| Payload | Observed static finding |
| --- | --- |
| `libKrunchJniarm64.so` | ELF64 AArch64, but `DT_NEEDED`: `libm.so.6`, `libc.so.6`, `libpthread.so.0`, `libdl.so.2`. **Desktop glibc, not an Android/Bionic build.** |
| `libKrunchJni64.so` | x86-64; glibc dependencies including `ld-linux-x86-64.so.2`. Wrong CPU and runtime for the requested Android target. |
| `KrunchJni64.dll` | Windows resource, not an Android ELF. Not executed or substituted. |
| `libKrunchJni64.dylib`, `libKrunchJniarm64.dylib` | macOS resources, not Android ELF libraries. Not executed or substituted. |

Java binding examples located in `org/valkyrienskies/physics_api_krunch`:

- `KrunchByteBuffer.getDirectBufferAddress(Ljava/nio/ByteBuffer;)J`
- `KrunchCollisionShapeFactory.createVoxelShape(IIIIIIIIIIIIJ)J`
- `KrunchCollisionShapeFactory.createBoxShape(DDD)J`

141 native declarations were parsed from real class files; each Linux ELF has 131 defined JNI-name exports observed by the tool. **11 declarations had no corresponding short/long name export observed**, concentrated in compound-shape methods. This is an unresolved ABI/call-path question, not proof that the desktop mod necessarily fails: unused declarations, dynamic registration and actual runtime paths must be investigated with upstream. No no-op JNI stubs were added.

The Java binding source classifier includes `shared_library_loader/KrunchPhysicsAPISharedLibraryLoader.java` and `KrunchBootstrap.kt`. The loader reads OS/CPU properties, maps platform library names, extracts resources and calls `System.load`/`System.loadLibrary`. **It already contains an Android-detection branch using `java.runtime.name`**; its presence does not supply Android binaries or establish correct detection under BLauncher's separate OpenJDK 17 process. The port must test the real Java 17 process and integrate a verified Android payload, not just flip `isAndroid`.

All inspected non-multi-release class entries in the published JAR/nested JARs have major version **61 or lower**. This passes a Java 17 bytecode screen, not JVM startup/JNI/rendering certification. `java17_bytecode_screen_passed` and per-version counts are in the JSON evidence.

## Dependency/licence and collaboration investigation

See [VS-DEPENDENCIES-LICENCES.md](VS-DEPENDENCIES-LICENCES.md) for per-component availability and boundaries. The VS wrapper's LGPL-3.0 text is preserved. The checked Maven POMs provide **no licence or SCM declarations**; that is not an unrestricted-use grant. Complete native and transitive licence clearance remains blocked.

Additional leads examined:

- The older public [deltanedas/Valkyrien-Skies-Krunch-Physics-API](https://github.com/deltanedas/Valkyrien-Skies-Krunch-Physics-API/tree/1f7b3e09f45cf6f7cd7092878443ae9d5a7cf65d) is a Kotlin adapter depending on older external `physics_api` and `krunch` artifacts; it is **not the matching native implementation**. No unrelated implementation was substituted.
- The `vs2termux` README asks readers to download/run a server setup script using a glibc shim. Those instructions were **not executed**. A desktop/glibc server setup is not the requested NDK/Bionic client port.
- `ValkyrienSkies/vs-core` returned GitHub 404 in this environment. Repository/issue searches did not identify a verified matching Android native implementation; search absence is not proof none exists.

A precise [upstream source/licensing enquiry draft](../third_party/valkyrien-android/UPSTREAM-REQUEST.md) is saved. It has **not been sent**. Legitimate options are an upstream Android target, permission/source access for a matching native implementation, or a suitably licensed upstream Android binary with matching API and build provenance. No credentials, licence acceptance, paid agreement or public issue were created.

## Tests and reproducibility

Final evidence collection: [run 47465648608, job 145501640186](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47465648608/job/145501640186), audit driver `4cbbf3f675df6bd7953ceca5dd5221a6b68069f8`. **The audit job succeeded; its result is `audit_completed_port_blocked_no_android_build`. This is not a successful Android build.**

- Seven offline inspector/transport tests passed locally. Hosted audit runs also passed the inspector fixture tests present in their pinned revisions. Tests cover exact JNI descriptors/mangling, malformed input, wrong CPU, actual glibc dependency observations, rejection of marker-only certification and evidence transport boundaries.
- The real official JAR was downloaded and SHA-512/size verified.
- Real NDK ELF headers, dependencies, notes, symbol versions and dynamic symbols were inspected. Native symbols/descriptors are static evidence only.
- Exact Maven POM/source classifiers were probed and available JVM source entries inventoried. Missing source was recorded, not fabricated.
- Complete structured evidence was recovered from hosted check annotations and saved in the repository, with raw-report SHA-256 `0e36d112c5d538a73ec0e9f4e3419297c8bf7ac96358240275d0c5b0ae528b5c`. Raw `llvm-readelf` text and NDK package metadata are also in the workflow's `vs-android-audit-evidence` artifact.
- Existing wow! wiring/native-gate, Rust-feature preservation, offline/Google-removal checks remain intact. No APK source change was made for this audit.

Commands and exact pins are in [third_party/valkyrien-android](../third_party/valkyrien-android/README.md). These are reproducible **audit** scripts. No pretend `cmake` project/native-build script is supplied for source that has not been obtained.

## Requested deliverables and installation status

| Requested deliverable | Delivered/status |
| --- | --- |
| 1. Android VS JAR | **Not produced — blocked.** |
| 2. Android ARM64 Krunch library | **Not produced — blocked.** No desktop binary relabelled. |
| 3. Reproducible build scripts | Reproducible source/artifact/JNI/ELF **audit scripts and pins** provided. Native engine build script cannot be completed without its real source/build inputs; not claimed delivered. |
| 4. Source patches | No speculative VS/native patch applied. Earlier Clockwork/Trackwork source patches remain separate. No stub/replacement engine invented. |
| 5. Dependency/licence report | Provided with explicit unknowns and source/rights blockers. Not a full native licence clearance. |
| 6. Automated results | Provided as structured JSON and this report; no Android runtime success claimed. |
| 7. Installation instructions | **Do not install an Android VS build from this work: none exists.** Keep existing worlds/instances and the published Create-only preview unchanged. Never copy the checked glibc natives into Android folders to force activation. |
| 8. Android 11+ report | This document: target policy specified, runtime support **unverified**. |

## Gates before any future activation/release

Obtain matching source/rights first. Then build real engine/JNI code for API 30+ / arm64-v8a with NDK/Bionic, verify the full dependency closure, JNI ABI/registration and source/build provenance, and handle the target Android 16 device's linker/page-size requirements. Preserve simulation/collision/rotation/forces and the mod/Core API using upstream regression data.

Run Android Java 17 JNI initialization and Forge 47.4.2 startup, new-world ship/collision/movement/force/rotation/save-reload tests, memory/thread/stability tests, then integration with Clockwork 0.5.7.2, Trackwork 1.2.3, Eureka 1.6.4 and Create 6.0.8. Separate automated/emulated results from actual HONOR phone gameplay evidence.

Only then integrate a hash-pinned, source-complete and verified artifact into a **new isolated** wow! preset with safe extraction/loading, API 30+/ARM64 checks and existing ownership/transaction/native protections. No incomplete payload is activated now, and no existing APK, instance or world was overwritten.
