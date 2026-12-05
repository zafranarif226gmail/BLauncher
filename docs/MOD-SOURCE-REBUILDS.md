# Clockwork / Trackwork / Eureka source rebuild results

**Historical builds:** The newer Trackwork 1.2.4 attempt and actual Eureka JAR download are recorded separately in [MOD-FORGE-DOWNLOADS.md](MOD-FORGE-DOWNLOADS.md). The earlier temporary outputs below were not retained.

Target: Minecraft **1.20.1** / Forge **47.4.2** / Java **17** / **Android 11+ (API 30), 64-bit launcher policy**.

**All three individual source-build jobs passed. This is NOT completion of their Android ports.** No phone gameplay, renderer or native-physics test was performed. The Valkyrien Skies/Core/Krunch engine and the launcher's native activation gate remain unchanged.

## Actual hosted outcomes

| Mod | Source-build result | Build evidence |
| --- | --- | --- |
| Clockwork 0.5.7.2 | **PASS** with the gyro AWT removal patch. Java-base-only regression passed for all 65,536 redstone-input combinations and integer bounds; full `:common:test` and `:forge:remapJar` tasks succeeded; root JAR bytecode/metadata checks passed. | [Run 47461427304, job 145487647601](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47461427304/job/145487647601), driver `11dd52e8c4dee7b3c35931bbdde4f7bbb3b83f58` |
| Trackwork 1.2.3 | **PASS** after scoping its Registrate mirror to the intended group and compiling against Forge 47.4.2. `test`, `jar`, `reobfJar` tasks and root JAR checks succeeded. No runtime behavior patch or Android gameplay claim. | [Run 47462543773, job 145491340181](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47462543773/job/145491340181), driver `8099feb74324e984a26978dfbb0203cfa5f66876` |
| Eureka 1.6.4 source tag | **PASS** for `:common:test`, `:forge:remapJar` and root JAR checks. Original VS dependency retained. No runtime behavior patch or Android gameplay claim. | [Run 47461427304, job 145487647369](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47461427304/job/145487647369), driver `11dd52e8c4dee7b3c35931bbdde4f7bbb3b83f58` |

Task success is recorded as reported by Gradle; tests may include tasks without test sources. No arbitrary full-mod test count is claimed. The standalone Clockwork signal test is explicitly counted by its test program.

Run **47461427304 has an overall failure** because its original Trackwork job failed on an unrelated Maven mirror HTTP 502 before the repository-scope fix. Clockwork and Eureka jobs in that run succeeded. The subsequent **Trackwork-only run 47462543773 succeeded**. Do not describe the first overall workflow as successful. Initial run 47460977282 was superseded/cancelled when check-annotation diagnostics were added.

Machine-readable check annotations and output identities are retained in [MOD-SOURCE-REBUILDS.json](MOD-SOURCE-REBUILDS.json). Source pins, properties, tasks, patch details and notices are in [third_party/mods](../third_party/mods/README.md).

## Build-output identities, not public downloads

| Temporary hosted output | Bytes | SHA-256 |
| --- | ---: | --- |
| `clockwork-1.20.1-0.5.7.2-blauncher-prep.1-forge-cae8bb2067.jar` | 11,263,885 | `8553a9b593bc3708384b2a10abb38660b5ec565bc511e713f9a3ef672d1e3ac1` |
| `trackwork-1.20.1-1.2.3-blauncher-prep.1.jar` | 576,073 | `d8457dd2916cc4f4a11d613b8cb84bc119ee5d7f2dc92755533437bc824c6209` |
| `eureka-1201-1.6.4-blauncher-prep.1+4228d9b742.jar` | 467,886 | `285a254acae9109079ce566a4c438cec346428f3dda34383a4574d04a18c64b6` |

These hashes describe actual files built/inspected in hosted runners, **not published release assets**. The workflow intentionally uploaded reports/logs only. Rebuilding does not establish permission to redistribute all bundled assets; Trackwork in particular has an explicit All Rights Reserved asset directory. A future distribution must resolve that boundary. Source pinning does not promise bit-for-bit reproducibility where upstream dependencies/plugins/timestamps are dynamic.

## What the checks do and do not prove

- Root mod JARs contain the expected Forge mod IDs/namespaces and distinguishable preparation versions. The 1,059 Clockwork, 103 Trackwork and 97 Eureka namespace classes inspected contain no direct AWT/Swing/JavaFX references; root class versions do not exceed Java 17's major 61.
- Required Valkyrien Skies declarations are retained. No missing dependency is disabled, renamed, replaced by a stub or marked optional to force loading.
- No root native entries were found in those three output JARs. **This does not mean their nested/external dependencies are Android compatible.** In particular it does not repair Krunch or certify VS physics.
- The Clockwork patch changes the JVM type of the gyro's exposed `redstonePower` property. Compatibility with external add-ons calling the old Point getter/setter is not established. Rendering and other runtime assumptions also remain untested.
- Android 11+ is already enforced by `WowPolicy.requireDevice` for wow! and retained in the source-build target. A Java mod JAR has no APK `minSdkVersion`; source compilation does not certify support on every API-30+ device. The launcher's unrelated older-Android features remain available.

**No new APK or rebuilt mod JAR release was published, and none of these rebuilt mods was installed/activated by this work.** The published 2.11.5 Create-only preview remains unchanged. Android VS physics integration, licence/distribution review and disposable-world phone tests are still required before a playable ship-mod release can be claimed.
