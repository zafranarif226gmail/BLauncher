# Experimental Forge 1.20.1 JAR downloads

**Fresh original-byte verification:** [REBUILT-JAR-VERIFICATION.md](REBUILT-JAR-VERIFICATION.md) records re-downloaded retained bundles, recursive Java 17 bytecode, licence/dependency checks and the missing original Trackwork 1.2.3 JAR. No Android activation is allowed.

**Current:** Clockwork and Eureka rebuild JAR bundles are now downloadable. Trackwork remains build-only due to asset restrictions. [Verified official Create, Trackwork, VS and other original JAR links](OFFICIAL-FORGE-1.20.1-DOWNLOADS.md) are available separately; those originals are not our rebuilds. None is an Android port.

These are **source rebuilds**, not Android ports, official upstream releases or a tested modpack. Target compiler/runtime baseline: Java 17 / Minecraft 1.20.1 / Forge 47.4.2. They retain their required VS/Core and other mod dependencies. No wow! preset, existing APK or instance/world was changed or activated.

## Version selection

The user selected checking the newest compatible versions rather than blindly repeating the earlier pins. GitHub upstream release tags and source properties were inspected. Newest matching **non-playtest release tags found**:

- Clockwork `release/0.5.7.2`, source `cae8bb20678c29d383dc2952c28d39c4dd837fba`.
- Trackwork `release.1.2.4`, source `a9c4c8dc42b5cf9dbbda976ef52dceeaf37622c9` — newer than the previously built 1.2.3.
- Eureka `release/1.6.4`, source `4228d9b742407f1fcca14f26593b5c011cb5c814`. Its upstream property still says 1.6.3; the preparation version explicitly labels the selected source tag.

Clockwork's numerically higher `release/1.1.0-beta4` refers to old Minecraft 1.18.2 Eureka-era source, not newer Clockwork 1.20.1. Clockwork `playtest/1.20.1/0.5.8*` tags were not selected as stable releases. This is not a guarantee about every distribution website's listings. Forge stays 47.4.2; the selection updates mod sources, not the Forge target.

## Clockwork rebuilt download — packaging issue resolved

[Download rebuilt Clockwork Forge JAR bundle](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47484573887/artifacts/15918111914)

Successful [run 47484573887, job 145563130464](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47484573887/job/145563130464), driver `a4add4b38af9b48c2bfd411711836d6593acfbf4`.

- File: `clockwork-1.20.1-0.5.7.2-blauncher-prep.1-external-architectury-forge-cae8bb2067.jar`
- Size: 10,759,996 bytes
- SHA-256: `d60f301b13a9660000d88b09c177e07dd3b142b5b20af2de1ac85b23520979df`
- Original pinned source unchanged: `cae8bb20678c29d383dc2952c28d39c4dd837fba`; reviewed AWT removal retained.
- Additional real source patch: `clockwork-external-architectury.patch` changes only the Forge dependency from `include(modApi(...))` to `modApi(...)`, with a prominent modification comment. Architectury **remains a mandatory external Forge mod >=9.1.12**, checked in the built JAR's metadata. It is not replaced by a stub, marked optional or bypassed. No Architectury binary is redistributed inside this variant.
- Packaging verifies that Architectury is not embedded, all inspected remaining nested libraries retain notices, the JAR hash matches the successful build, and there are no unexpected root/nested native payloads. It retains the upstream Apache licence, warnings, source patches, checksums and exact build provenance.
- Real full-mod compilation/remapping and the Java-base-only gyro signal regression passed. 1,059 mod classes, root maximum Java class major 61 and no direct namespace AWT/Swing/JavaFX references. Forge/client runtime and Android physics remain **unverified**.

The ZIP contains the actual `.jar` plus provenance/licences/checksums. Extract it rather than placing the ZIP itself in a mods directory. GitHub may require sign-in. Artifact retention: 14 days. Do not use both this preparation JAR and the official original Clockwork JAR in the same instance. The preparation patch changes the gyro property ABI; external addon compatibility is unverified. Clockwork's other required dependencies (including real VS physics and Kelvin) are retained.

The official external [Architectury 9.2.14 Forge JAR](https://cdn.modrinth.com/data/lhGA9TYQ/versions/1MKTLiiG/architectury-9.2.14-forge.jar) and pinned [Kelvin 0.5.2 Forge JAR](https://cdn.modrinth.com/data/dJYaD0al/versions/ksuir4gC/kelvin-1.20.1-0.5.2.jar) are linked to author publications, not rehosted. These versions have not been integrated/gameplay-tested together.

## Historical first download build run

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

Diagnostic build output (not downloadable): `clockwork-1.20.1-0.5.7.2-blauncher-prep.1-forge-cae8bb2067.jar`, 11,263,888 bytes, SHA-256 `e95e4aafe24530d7eca4bb8ccc14bf5b811b6b3a1b4c877aa4dbaae83f1a4cde`. Clockwork's 1,059 inspected mod classes have maximum class major 61, with no direct namespace desktop-UI references; its standalone Java-base-only signal regression passed. **No Clockwork JAR artifact was uploaded by that failed run.** The later external-Architectury source-build variant above resolves this packaging blocker without redistributing Architectury.

Both earlier runs have an overall **failure** due to Clockwork packaging, despite successful source compilation of all three mods. Eureka's successful job/artifact remains downloadable independently. Structured observations and exact output hashes are retained in [MOD-FORGE-DOWNLOADS.json](MOD-FORGE-DOWNLOADS.json). Different compilation output hashes across retries are not hidden or described as bit-identical reproducibility.

## Scope and safety

The approved packaging script copies the original verified JAR unchanged and includes upstream licensing/attribution, source patches, the exact build report and SHA-256. It rejects Trackwork outright, unexpected native payloads, changed output, unexpected bundled libraries or missing licence/notice information. Seven offline source-build/packaging fixture tests now pass, including mandatory external Architectury preservation and rejection of a bundled Architectury copy. The successful Clockwork job ran the six tests present in its pinned driver; the seventh was added afterward and passed locally. Two separate official-link selection tests pass. Seven separate VS inspector tests pass; existing wow!, Rust-stage and no-Google feature verifiers pass. These tests are not Forge/client runtime tests.

The sandbox cannot fetch GitHub Actions artifacts from their blob-storage redirect host, so hosted checksums/packaging results are retained as evidence; no local inspection of downloaded production JARs is claimed. Use the actual GitHub artifact links above to retrieve the retained binaries.

**Android:** These JARs still require Valkyrien Skies, whose existing native Krunch ARM64 payload is glibc-linked. No compatible Android replacement was built. No Android JNI, Forge startup, ship physics, gameplay or stability test is claimed. Do not bypass the launcher native gate or use an existing world for experiments. See [VS-ANDROID-REPORT.md](VS-ANDROID-REPORT.md).

**Other mods:** This stage does not build a custom Create JAR or an Android Valkyrien Skies/Krunch artifact; verified official original links are supplied separately and clearly labelled. No automatic installation or release is performed.
