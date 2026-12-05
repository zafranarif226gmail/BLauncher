> **Technical feasibility proposal:** [VS-ANDROID-FEASIBILITY.md](../../docs/VS-ANDROID-FEASIBILITY.md) and [buildable milestone roadmap](../../docs/VS-ANDROID-ROADMAP.md). These go beyond the historical source audit, examine public PhysX/Jolt and the Valdroid lead, and preserve the distinction between plausible engineering and demonstrated Android support. No existing installation is changed.

# Valkyrien Skies Android port: evidence and source gate

**Status: audit only; no Android port, Krunch build or release is implemented by this directory.**

The target is Android 11+ / API 30, arm64-v8a, Minecraft 1.20.1, Forge 47.4.2, Android Java 17. The reported target phone is HONOR NLA-NX1 / Android 16. No physical device is connected to this build environment.

## Exact baseline

`audit-target.json` pins the VS `release/2.4.11` Git commit `9a09dd2609d482948f261a02c8103c1ba44ba5c1` and independently pins the actual wow! Modrinth release `pOkdwuUh` by SHA-512. A tag name is not proof that every binary was produced from that Git commit; compare dependency/native hashes before inferring provenance.

The release source declares:

- VS Core: `org.valkyrienskies.core:{api,internal,util,impl}:1.1.0+cf208d8b56`.
- Physics adapter: `org.valkyrienskies:physics_api_krunch:1.0.0+69647b99c1` (the source property is named `krunch_version`; this is **not automatically the native engine's own revision**).
- Physics interface: `org.valkyrienskies:physics_api:1.0.0+e0c015f294`.

The hosted audit also found public source classifiers for Core API/internal interfaces and the physics API/Java JNI binding layer. Core `impl` and `util` source classifier requests returned 404, and no native implementation/build sources were located in the checked archives. All five native resources in `physics_api_krunch:1.0.0+69647b99c1` match the actual published VS JAR byte-for-byte. This is binary payload provenance, not identification of the independent native engine source commit.

The exact source tree has an empty `.gitmodules` and no Git submodule entries. `settings.gradle` supports a separately supplied `vs-core` directory, but it is not in that tree. No C/C++/CMake engine implementation was found in the pinned wrapper tree. The full external implementation audit therefore remains blocked until source is obtained.

## Reproduce evidence collection

Offline inspector tests:

```sh
python3 -m unittest discover -s .github/scripts -p test_vs_binary_inspection.py -v
```

The manual **VS Android source and native audit ONLY** Actions workflow checks out the pinned public source, obtains Android NDK `27.2.12479018` inspection tools, verifies the official VS download's SHA-512/size, inventories the source/dependencies and collects:

- Java native method descriptors, JNI name candidates and loader-related class constants.
- NDK `llvm-readelf` ELF headers, dynamic dependencies, notes, symbol-version requirements and dynamic JNI symbols. Libraries are read, **never loaded/executed**.
- Maven POM dependency/licence metadata and the availability/content inventory of published source classifiers for Core/physics/Krunch components.
- Native binary hashes that can connect a Maven Krunch artifact to the native payload actually embedded in the published VS JAR.

The script follows no redirects and accepts downloads only from the official Modrinth API/CDN and VS Maven. Missing Maven source classifiers are recorded, not replaced with invented sources. Source classifier availability alone does not prove that the complete native implementation or suitable rights are present.

Equivalent command in an environment with those sources, NDK and network access:

```sh
python3 .github/scripts/audit_vs_android.py \
  --source /path/to/pinned/Valkyrien-Skies-2 \
  --reports artifacts/vs-android-audit \
  --readelf "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"
```

An audit can finish successfully **while explicitly reporting the port blocked**. It cannot mark a release ready. Raw reports are uploaded as `vs-android-audit-evidence`; no APKs, JARs or native binaries are published by this workflow. This is a reproducible audit script, **not a pretend native-build script**. No CMake project, compiler flags or ABI shim are fabricated for an unavailable engine.

The complete structured result is saved at [docs/VS-ANDROID-AUDIT.json](../../docs/VS-ANDROID-AUDIT.json), with per-stage conclusions in [VS-ANDROID-REPORT.md](../../docs/VS-ANDROID-REPORT.md) and the [dependency/licence report](../../docs/VS-DEPENDENCIES-LICENCES.md).

To recover a fresh blocked report from the repository's hosted job without downloading native binaries, use a **new** output filename:

```sh
python3 .github/scripts/collect_vs_audit.py --job 145501640186 \
  --output artifacts/vs-android-audit-recovered.json
```

The collector validates completeness, bounded decompression, job success, pinned source and blocked-report flags. It refuses to overwrite files or write an APK. Raw `llvm-readelf` text remains in the Actions evidence artifact; the saved JSON retains the parsed dependencies, symbols, hashes and JNI declarations.

## Genuine port gate

Before implementing a native build, obtain the exact native physics implementation, JNI bridge/generator sources, complete native dependency graph, corresponding Core source/API, build instructions and applicable licences/redistribution rights. Record upstream commits, toolchain inputs, build options and source hashes. A prebuilt Android library offered by upstream must also have exact JNI/Core compatibility, trustworthy build provenance and permitted use/distribution.

Then build **real engine code** with NDK/Bionic for API 30+ / arm64-v8a. Verify all transitive ELF dependencies and exported/dynamically registered JNI methods; preserve calling conventions, buffer ownership, exception/thread attachment behavior and physics semantics. Test Android 16's page-size/linker requirements as well as the API-30 minimum. `llvm-readelf` observations alone cannot establish any of these runtime properties.

No Java/JNI empty stub, unrelated ARM64 library, Linux/glibc shim, fake Android note or check bypass is acceptable. Architecture/name matching alone is insufficient. The native inspector intentionally never certifies provenance or runtime merely from an Android marker.

## Installation and BLauncher boundary

**There is no Android VS build to install from this work.** Do not extract the existing glibc libraries into Android native folders or copy the audited desktop JAR into a working instance to force activation. Keep the published Create-only preview and all existing instances/worlds unchanged.

When an actual port passes native/JNI/Forge/physics tests, integration must use a new isolated wow! preset, verify complete artifact hashes and matching Android dependencies before activation, extract only verified ABI-appropriate files without path traversal/overwriting user files, and load through the matching Core/JNI implementation. It must retain Android API/bitness, ownership, integrity and transactional safety checks. No incomplete payload is activated now.

Clockwork 0.5.7.2, Trackwork 1.2.3, Eureka 1.6.4 and Create 6.0.8 remain the integration targets. Previous source rebuilds and range checks are not proof of integrated behavior; external add-on ABI compatibility also needs runtime tests.

## Licence and collaboration

The pinned wrapper's LGPL-3.0 text is preserved as `LICENSE.upstream`; this is not evidence that external Core/Krunch/native code has the same licence. POM licence claims and source-classifier observations must be reported per component. Source/binary availability is not permission to redistribute modified assets or native dependencies. Preserve all applicable notices and review LGPL corresponding-source/relinking obligations before distribution.

See `UPSTREAM-REQUEST.md` for a draft enquiry. It has not been sent, and no credentials/private source access are requested in chat. See `docs/VS-ANDROID-REPORT.md` for final per-stage status and missing deliverables.
