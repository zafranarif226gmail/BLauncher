# VS Android dependency, source and licence report

**No native redistribution clearance or complete transitive engine audit is claimed.** This report covers the exact public VS 2.4.11 source and published first-party Maven components probed in [VS-ANDROID-AUDIT.json](VS-ANDROID-AUDIT.json). It does not turn missing licence declarations into permission.

## Source/component availability

| Exact component | POM | Published `sources.jar` | Observed source contents / licence boundary |
| --- | --- | --- | --- |
| VS wrapper source `9a09dd2609d482948f261a02c8103c1ba44ba5c1` | Git source | Available | LGPL-3.0 root licence preserved at `third_party/valkyrien-android/LICENSE.upstream`. Empty `.gitmodules`, no gitlinks, no native engine implementation/build candidates. |
| `org.valkyrienskies.core:api:1.1.0+cf208d8b56` | HTTP 200 | HTTP 200 | 97 JVM source entries, no native source entries. POM has no licence/SCM declarations; no standalone licence file found in the inspected source archive. |
| `org.valkyrienskies.core:internal:1.1.0+cf208d8b56` | HTTP 200 | HTTP 200 | 65 JVM source entries, no native source entries. Same metadata/licence limitation. |
| `org.valkyrienskies.core:util:1.1.0+cf208d8b56` | HTTP 200 | **HTTP 404** | Matching source classifier not available at the checked official path. POM licence/SCM fields empty. |
| `org.valkyrienskies.core:impl:1.1.0+cf208d8b56` | HTTP 200 | **HTTP 404** | Complete Core implementation source not obtained. POM licence/SCM fields empty. |
| `org.valkyrienskies:physics_api_krunch:1.0.0+69647b99c1` | HTTP 200 | HTTP 200 | 37 JVM source entries including JNI declarations and a loader, **no native implementation/build entries or embedded source archives**. Matching binary JAR bundles all five natives found in the published VS JAR. POM licence/SCM fields empty. |
| `org.valkyrienskies:physics_api:1.0.0+e0c015f294` | HTTP 200 | HTTP 200 | 59 JVM source entries, no native source entries. POM licence/SCM fields empty. |

The checked POM `project_url` and SCM URL/connection/tag fields are empty for all six Maven components. Source classifier paths, content hashes, dependency declarations and file inventories are preserved in the JSON. HTTP 404 describes that path/revision at audit time; it is not proof the source exists nowhere else.

## Native platform/dependency findings

The actual ARM64 `libKrunchJniarm64.so` has SHA-256:

`02e49e0e679445803b14d1291c51194438b2a45e04e3c2fcab760186dad2bbbb`

NDK `llvm-readelf` reports these dynamic dependencies:

- `libm.so.6`
- `libc.so.6`
- `libpthread.so.0`
- `libdl.so.2`

These are desktop GNU/glibc runtime names, not Android/Bionic dependencies. Legitimate resolution is to rebuild the actual source and its dependencies for Android, not rename these names or insert unrelated libraries. The x86-64 ELF also requests `ld-linux-x86-64.so.2`; Windows/macOS resources are different formats and cannot be used as Android substitutes.

Dynamic dependencies do **not** identify statically linked physics/math/collision libraries, compiler options, JNI generator versions or licence obligations. The unavailable native build graph must provide those. No C++ language standard, native compiler revision or complete third-party physics licence list is invented from binary strings.

## JVM/compiler/build assumptions

The available release wrapper uses Gradle 8.3, Kotlin plugin 2.0.0, Java/Kotlin bytecode target 17, Architectury 3.4.146 and Loom 1.3.355, with Forge `1.20.1-47.4.2`. Native engine build configuration is not present in that wrapper checkout.

The declared build dependency inventory is in `audit.source_audit.declared_dependencies` in the JSON report. It includes Core/physics, Kotlin, JOML/JOML primitives, Guava, FastUtil, Apache Commons Math, Jackson and its forks/modules, Dagger, serialization/schema libraries and numerous optional mod compatibility integrations. They are not all native dependencies, and a declaration is not evidence that every dependency is used in the final runtime.

Source/POM declarations and final nested-JAR inventories must be reconciled with an actual future build. A complete native/transitive licence audit remains blocked, especially for shaded/static implementation components. The wrapper's LGPL licence is not automatically the licence of every included component; public Maven download access is not a modified-redistribution grant. Before release, preserve applicable notices and establish corresponding-source/relinking obligations, native dependency terms and asset rights with upstream.

## Investigated alternatives and collaboration

- The older public `deltanedas/Valkyrien-Skies-Krunch-Physics-API` source at `1f7b3e09f45cf6f7cd7092878443ae9d5a7cf65d` has an Apache-2.0 root licence. Its Kotlin adapter references `physics_api:1.0.0+e6f7e5f1c5` and an external `krunch:1.0.0+f64f406c73`; it is not the current native implementation and does not establish rights to current native code.
- A Termux/glibc server project was excluded as the wrong target. Its README asks readers to execute a setup script; that script was not executed. A server shim is not an NDK client physics port.
- `ValkyrienSkies/vs-core` returned 404. GitHub repository/issue searches did not locate a verified matching Android port; those searches are not exhaustive proof of absence.
- The saved [upstream enquiry draft](../third_party/valkyrien-android/UPSTREAM-REQUEST.md) asks for exact native/Core source revisions, JNI/build/dependency sources, existing Android targets and licensing/distribution terms. It is not posted and creates no agreement.

The next legitimate prerequisite is matching source/rights or an upstream Android build with matching JNI/API and verifiable provenance. Until then, leave Android port/build/integration statuses blocked. No unrelated engine or binary is substituted, and no restricted native source/assets/binaries are repackaged into a public release by this audit.
