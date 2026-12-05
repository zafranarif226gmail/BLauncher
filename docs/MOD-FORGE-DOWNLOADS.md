# Experimental Forge 1.20.1 JAR downloads

These are **source rebuilds**, not Android ports, official upstream releases or a tested modpack. Target compiler/runtime baseline: Java 17 / Minecraft 1.20.1 / Forge 47.4.2. They retain their required VS/Core and other mod dependencies. No wow! preset, existing APK or instance/world was changed or activated.

## Version selection

The user selected checking the newest compatible versions rather than blindly repeating the earlier pins. GitHub upstream release tags and source properties were inspected. Newest matching **non-playtest release tags found**:

- Clockwork `release/0.5.7.2`, source `cae8bb20678c29d383dc2952c28d39c4dd837fba`.
- Trackwork `release.1.2.4`, source `a9c4c8dc42b5cf9dbbda976ef52dceeaf37622c9` — newer than the previously built 1.2.3.
- Eureka `release/1.6.4`, source `4228d9b742407f1fcca14f26593b5c011cb5c814`. Its upstream property still says 1.6.3; the preparation version explicitly labels the selected source tag.

Clockwork's numerically higher `release/1.1.0-beta4` refers to old Minecraft 1.18.2 Eureka-era source, not newer Clockwork 1.20.1. Clockwork `playtest/1.20.1/0.5.8*` tags were not selected as stable releases. This is not a guarantee about every distribution website's listings. Forge stays 47.4.2; the selection updates mod sources, not the Forge target.

## First download build run

[Run 47481578756](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47481578756), build driver `182df43e2f0d1a08b92242de07cdcb1b46e535e2`:

| Mod | Source compilation / checks | Download packaging |
| --- | --- | --- |
| Clockwork 0.5.7.2 | PASS, including Java-base-only gyro signal regression and namespace/root JAR screens | First packaging check failed; diagnostic rerun confirmed the missing bundled Architectury notice below. Do not describe this original overall workflow as successful. |
| Trackwork 1.2.4 | PASS, 103 mod classes, max Java major 61, no direct namespace desktop-UI references | Intentionally **withheld**: bundled asset licence says All Rights Reserved. No complete rebuilt JAR uploaded. |
| Eureka 1.6.4 | PASS, 97 mod classes, max Java major 61, no direct namespace desktop-UI references | PASS; actual JAR, licence, notices/checksum/provenance and warnings uploaded. |

### Eureka download

[Download experimental Eureka Forge JAR bundle](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47481578756/artifacts/15916986423)

GitHub Actions supplies a ZIP. Sign in to GitHub if prompted, download and extract it: the actual `.jar` is inside alongside the licence, warnings and checksums. The ZIP itself is not a mod. Artifacts have 14-day retention, not permanent release hosting.

- File: `eureka-1201-1.6.4-blauncher-prep.1+4228d9b742.jar`
- Size: 467,886 bytes
- SHA-256: `0840bcdae209e6dbf9d2f363dd9799429b2cb159693c6fe862a3e50d5b37915a`
- Build job: `145553540965`.

### Trackwork output identity (not distributed)

- File: `trackwork-1.20.1-1.2.4-blauncher-prep.1.jar`
- Size: 577,296 bytes
- SHA-256: `47905088c2e704edf698d4a4bb52226748c601c03b01253979ea6be84fe52fbd`
- Build job: `145553540984`.
- Its root MIT code licence explicitly excludes `src/main/resources/assets/trackwork`; that directory contains ARR notices. Rebuilding does not grant permission to redistribute those assets, and no empty/stub asset replacement is supplied as a complete working mod.

## Clockwork diagnostic rerun

[Run 47482768069](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47482768069), driver `2ee1c4838cd2bffaee732a938e75962b7df0129e`, job `145557339499`: source compilation **passed** again; download packaging **failed**. Exact retained exception:

> Bundled dependency has no retained licence/notice: META-INF/jars/architectury-forge-9.1.12.jar

Architectury is LGPL-3.0; this is a missing-notice/source-compliance review issue, not a claim that Architectury prohibits redistribution. The gate was not disabled. A future complete Clockwork download must supply the appropriate Architectury notices and corresponding-source/compliance material, or use a properly rebuilt unbundled distribution that retains the required external Architectury dependency. Neither a silent dependency deletion nor a fake stub is supplied.

Diagnostic build output (not downloadable): `clockwork-1.20.1-0.5.7.2-blauncher-prep.1-forge-cae8bb2067.jar`, 11,263,888 bytes, SHA-256 `e95e4aafe24530d7eca4bb8ccc14bf5b811b6b3a1b4c877aa4dbaae83f1a4cde`. Clockwork's 1,059 inspected mod classes have maximum class major 61, with no direct namespace desktop-UI references; its standalone Java-base-only signal regression passed. **No Clockwork JAR artifact was uploaded.**

Both runs have an overall **failure** due to Clockwork packaging, despite successful source compilation of all three mods. Eureka's successful job/artifact remains downloadable independently. Structured observations and exact output hashes are retained in [MOD-FORGE-DOWNLOADS.json](MOD-FORGE-DOWNLOADS.json). Different compilation output hashes across retries are not hidden or described as bit-identical reproducibility.

## Scope and safety

The approved packaging script copies the original verified JAR unchanged and includes upstream licensing/attribution, source patches, the exact build report and SHA-256. It rejects Trackwork outright, unexpected native payloads, changed output, unexpected bundled libraries or missing licence/notice information. Six offline source-build/packaging fixture tests pass. Seven separate VS inspector tests pass; existing wow!, Rust-stage and no-Google feature verifiers pass. These tests are not Forge/client runtime tests.

The sandbox cannot fetch GitHub Actions artifacts from their blob-storage redirect host, so hosted checksums/packaging results are retained as evidence; no local inspection of downloaded production JARs is claimed. Use the actual GitHub artifact links above to retrieve the retained binaries.

**Android:** These JARs still require Valkyrien Skies, whose existing native Krunch ARM64 payload is glibc-linked. No compatible Android replacement was built. No Android JNI, Forge startup, ship physics, gameplay or stability test is claimed. Do not bypass the launcher native gate or use an existing world for experiments. See [VS-ANDROID-REPORT.md](VS-ANDROID-REPORT.md).

**Other mods:** This stage does not build or supply a new Create JAR or an Android Valkyrien Skies/Krunch artifact. No automatic installation or release is performed.
