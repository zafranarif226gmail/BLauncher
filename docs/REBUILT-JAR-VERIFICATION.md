# Retained rebuilt JAR verification and inactive Android quarantine

## Outcome

**Clockwork 0.5.7.2 and Eureka Ships 1.6.4 were freshly downloaded into an isolated GitHub-hosted quarantine and verified without executing or modifying them. The exact rebuilt Trackwork 1.2.3 JAR was not retained and could not be downloaded or freshly byte-verified.** It was not replaced by the official 1.2.3 JAR or the later 1.2.4 rebuild.

Successful verification evidence: [run 47487385989, job 145572072104](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47487385989/job/145572072104), driver `f7bad2a747c0c68f865a6b89b04d2856a6223b8d`. The job succeeds at **evidence collection/static verification**, not at Android physics. Its explicit result is `verification_completed_trackwork_unavailable_no_activation`.

Full original-file observations: [REBUILT-JAR-VERIFICATION.json](REBUILT-JAR-VERIFICATION.json).

## Actual rebuilt JAR downloads and SHA-256

These GitHub links download the retained **original bundles**, containing actual JARs plus licences, patches, checksums and provenance. They are not permanent raw `.jar` release assets. Sign in to GitHub if prompted and extract the ZIP; do not treat the ZIP as a mod. The checksums below identify the **JAR inside**, not the ZIP. Artifacts have 14-day retention; keep included notices/patches when retaining or redistributing a permitted bundle.

### Clockwork 0.5.7.2 — retained and freshly verified

[Download rebuilt Clockwork bundle](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47484573887/artifacts/15918111914)

- File: `clockwork-1.20.1-0.5.7.2-blauncher-prep.1-external-architectury-forge-cae8bb2067.jar`
- Size: **10,759,996 bytes**
- SHA-256: `d60f301b13a9660000d88b09c177e07dd3b142b5b20af2de1ac85b23520979df`
- Exact source/build identity and original build receipt match the quarantined bytes.
- Hash before/after recursive read-only inspection matches; no repackaging or version change.

### Eureka Ships 1.6.4 — retained and freshly verified

[Download rebuilt Eureka bundle](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47481578756/artifacts/15916986423)

- File: `eureka-1201-1.6.4-blauncher-prep.1+4228d9b742.jar`
- Size: **467,886 bytes**
- SHA-256: `0840bcdae209e6dbf9d2f363dd9799429b2cb159693c6fe862a3e50d5b37915a`
- Exact source/build identity and original build receipt match the quarantined bytes.
- Hash before/after recursive read-only inspection matches; no repackaging or version change.

### Trackwork 1.2.3 — historical identity only, not a download

- Original successful build: [run 47462543773, job 145491340181](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47462543773/job/145491340181).
- Original filename: `trackwork-1.20.1-1.2.3-blauncher-prep.1.jar`
- Historical size: **576,073 bytes**
- Historical SHA-256: `d8457dd2916cc4f4a11d613b8cb84bc119ee5d7f2dc92755533437bc824c6209`
- **No rebuilt JAR download exists in the checked retained artifacts.** This hash is not a newly downloaded/verified file and is intentionally omitted from `SHA256SUMS.available`.

The original Trackwork run retained only [report artifact 15908640329](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47462543773/artifacts/15908640329), approximately 3 KiB. That report was freshly downloaded in the verification job and its successful build status/output identity matched the historical record. A report is not the actual JAR.

All paginated repository Actions artifacts named Trackwork were reports only. No matching mod release asset appeared in the checked first 100 release records, and no Trackwork JAR was found in local `artifacts/`, `third_party/` or `.cache/`. These are the checked locations, not a claim about every possible external copy. A later fresh source build would be a **new artifact**, not recovery of the missing original bytes, and cannot be assumed to have the old hash.

## Minecraft, Forge and Java verification

| Check | Clockwork retained bytes | Eureka retained bytes | Trackwork 1.2.3 |
| --- | --- | --- | --- |
| Correct mod ID and distinct preparation version | PASS | PASS | Historical build report only |
| Minecraft 1.20.1 within declared range | PASS: exact `1.20.1` | PASS: `[1.20.1,)` | Historical: exact `1.20.1` |
| Forge 47.4.2 within declared range | PASS: `[47,)` | PASS: `[47.0.18,)` | Historical: `[47,)`; original rebuild used 47.4.2 |
| Language-loader metadata | `javafml [47,)` accepts the checked Forge candidate | `kotlinforforge [3.12.0,)` accepts candidate KFF 4.11.0 | Historical `javafml` build; no fresh byte check |
| Recursive Java 17 bytecode screen, including nested JARs | PASS: **1,188 classes**, majors 61×1,061 / 52×119 / 50×8 | PASS: **192 classes**, majors 61×99 / 52×86 / 50×7 | Historical root screen: maximum 61; no fresh recursive result |
| Preview / >Java-17 eligible bytecode | None observed | None observed | Not freshly checked |
| Embedded native payloads in these addon JARs | None observed recursively | None observed recursively | Historical root observation only |
| Actual Forge startup, JNI and Android gameplay | **NOT RUN** | **NOT RUN** | **NOT RUN** |

These recursive class counts include bundled library classes and some classes outside the mod namespace. They are not comparable to the earlier namespace-only 1,059 Clockwork / 97 Eureka class counts. No class-version failure was hidden by counting only the mod namespace. No Java-18+ multi-release entries were ignored in these actual two bundles (the verifier can record such Java-17-ineligible branches separately).

**Compatibility interpretation:** the earlier builds used the stated Java/Forge baseline, and the fresh bytes satisfy the recorded metadata/class-version checks. This is **not proof** all referenced JVM methods, mixins, native libraries or render paths work under Forge 47.4.2 on Android. Those runtime checks remain mandatory.

## Required dependencies, not installed or certified

The fresh verifier checks declared mandatory ranges against a **metadata-only candidate version map**. It neither downloads a playable modpack nor proves API/implementation linkage or that the required dependencies are present in an Android game process.

| Mod | Mandatory runtime declarations observed |
| --- | --- |
| Clockwork | Forge `[47,)`; MC `1.20.1`; VS `[2.4.8,)`; Kelvin `[0.5.2,)`; Create `[6.0.7,)`; Architectury `[9.1.12,)` |
| Eureka | Forge `[47.0.18,)`; MC `[1.20.1,)`; VS `[2.4.10,)`; Kotlin-for-Forge language loader `[3.12.0,)` |
| Trackwork 1.2.3, historical report only | Forge `[47,)`; MC `1.20.1`; VS `[2.4,)`; Create `[6.0.0,6.1.0)` |

Candidate map used only for numeric declared-range checks: VS 2.4.11, Create 6.0.8, Architectury 9.2.14, Kelvin 0.5.2, KFF 4.11.0, Forge 47.4.2 and MC 1.20.1. These are not newly installed files. Transitive dependency closure, Core implementation coupling, mixins and combined gameplay remain unverified. Clockwork's external-Architectury variant **retains the mandatory dependency**; it does not add a stub or remove its check.

## Licence and redistribution review

- **Clockwork/Eureka:** original bundle `LICENSE.upstream` text matched the preserved Apache-2.0 text. Redistribution is subject to its notice/modification/attribution requirements; preserve the bundled notices, source patches and provenance. Their actual nested MixinExtras JARs contain **MIT grant/disclaimer text and copyright notices**, including the second nested library layer. The fresh report retains each notice's path, hash and copyright lines.
- **Clockwork:** this distinct source-built variant does not redistribute Architectury inside the JAR; the genuine external mod remains required. This avoids the previously missing bundled Architectury notice problem without weakening required dependencies. The existing gyro property ABI change remains an integration risk, not legal/runtime clearance.
- **Trackwork:** root MIT code terms explicitly exclude its ARR asset directory. No permission to redistribute the complete rebuilt asset-containing JAR was established. Its original JAR is also unavailable; source compilation/historical hashes grant neither file availability nor asset permission.
- **External/native components:** this is not blanket legal clearance of VS/Core/Krunch, Create assets or every transitive dependency. Their separate source/rights and runtime gates remain in force. No provider API access or public download link is treated as redistribution permission.

No restricted Trackwork assets or native engine binary are newly rehosted. The verification workflow uploads **reports only**; original Clockwork/Eureka artifacts remain unchanged at their original links.

## Separate experimental directory and original preservation

Created [experimental/android-physics-testing](../experimental/android-physics-testing/README.md), containing an inactive exact-identity manifest and [available-JAR checksum list](../experimental/android-physics-testing/SHA256SUMS.available), with ignored `originals/`, `reports/` and `scratch/` areas. It has **no `mods/` directory or game registration**. Its manifest has `activation_allowed=false` and `android_verified=false`.

The local `originals/` is an empty reserved scaffold: no local JAR presence is claimed, because this sandbox cannot fetch GitHub Actions' blob-storage redirects. The verification job downloaded the actual retained files into its own `retained-quarantine/originals/` workspace and read them unchanged; it did not install or execute them. Local existing JARs, APKs, game directories and worlds were not modified. Reports distinguish hosted-byte verification from local file presence.

## Continuing the genuine VS/Krunch Android port

New M1.1 output: [VS-JNI-CONTRACT.json](VS-JNI-CONTRACT.json), generated by `.github/scripts/export_vs_jni_contract.py` from the previously verified actual VS release audit. It reconstructs and validates **141 native method descriptors/JNI names**, records matching export names per inspected ELF and preserves **11 unresolved name matches** for upstream/registration/call-path investigation. It generates **no native stub or replacement engine** and sets Android/runtime/activation flags false.

This starts the [M1 contract workstream](VS-ANDROID-ROADMAP.md); it does not complete the Java execution harness, full addon implementation-symbol linkage or native source port. Matching authorized Krunch/JNI implementation/build inputs, native dependency versions, direct-buffer layouts and an upstream Core integration path remain required. The [source/feasibility investigation](VS-ANDROID-FEASIBILITY.md), including the unresolved Valdroid lead, continues; no upstream request was sent or private access/licence accepted by this task.

## Reproduction and validation

```sh
# Verifies originals only in independent GitHub Actions quarantine; no source rebuild/activation.
gh workflow run mod-source-rebuild.yml --ref arena/3d10ec35-blauncher -f mod=verify-retained

# Local static-contract export from committed evidence, using a NEW JSON output path.
python3 .github/scripts/export_vs_jni_contract.py --output artifacts/vs-jni-contract-copy.json

python3 -m unittest discover -s .github/scripts -p test_retained_mods.py -v
python3 -m unittest discover -s .github/scripts -p test_vs_jni_contract.py -v
```

**28 offline tooling tests passed** across the existing inspector/source-build/official-link/feasibility suites and the new retained-original/JNI-contract suites. Existing wow!, Rust-stage and no-Google preservation verifiers passed.

Original JARs are read only; hash/receipt mismatch, unexpected files, unsupported ranges, malformed/unsafe/nested archives, newer/preview eligible bytecode and unexpected native payloads fail verification. The preservation/negative tests are fixtures, not evidence of game compatibility. Existing wow!/Rust/no-Google protections remain intact.

**No mod activation is permitted until a genuine VS/Krunch Android implementation and the required runtime/physics/device tests are established.**
