# Requested Valkyrien Skies / Trackwork Forge builds

## Result: both source compilations succeeded; JAR delivery is NOT complete

[Successful hosted run 47488508382](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47488508382), driver commit `8335a9b`, compiled pinned upstream source with Java 17 for Minecraft 1.20.1 / Forge 47.4.2. These are actual new Forge JAR outputs, not renamed official downloads, empty markers, or Android native ports.

**The workflow retained reports/logs only. It did not retain the compiled JAR bytes. Neither evidence link below is a mod download.** The outputs existed on isolated ephemeral runners; no local testing-instance JAR, APK, world or installation was changed. Build success must not be described as downloadable artifact delivery.

| Mod | Actual new JAR | Size | Build evidence only |
|---|---|---:|---|
| Valkyrien Skies 2.4.11 | `valkyrienskies-120-2.4.11-blauncher-prep.1-forge-rebuild+9a09dd2609.jar` | 27,753,137 bytes | [Job](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47488508382/job/145575620988) · [Report/log bundle](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47488508382/artifacts/15919189966) |
| Trackwork 1.2.3 | `trackwork-1.20.1-1.2.3-blauncher-prep.1-rebuild.2.jar` | 576,086 bytes | [Job](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47488508382/job/145575621033) · [Report/log bundle](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47488508382/artifacts/15919981005) |

SHA-256 values observed from the actual hosted outputs (not downloadable or locally retained bytes):

```text
905111127cfd2624be77524e0bb3a56fbaa5a1a68cc1f2229ed313d17d797571  valkyrienskies-120-2.4.11-blauncher-prep.1-forge-rebuild+9a09dd2609.jar
8e39431aadded27a9e0c5bb044c050cd940a07155b423fd8656ea46d9aa56e57  trackwork-1.20.1-1.2.3-blauncher-prep.1-rebuild.2.jar
```

The machine-readable [receipt](REQUESTED-FORGE-BUILDS.json) records pins, tasks, patches, evidence locations and the distinct first attempt. Artifact retention is 14 days, subject to GitHub availability and sign-in requirements. This receipt is durable metadata, not a replacement for retaining binaries.

## What actually ran

- **VS:** commit `9a09dd2609d482948f261a02c8103c1ba44ba5c1`, Gradle 8.3, `:common:test :forge:remapJar`. Compiled 662 VS-namespace classes. Recursive bytecode inspection covered 8,033 classes, all class majors <=61 (Java 17). All five embedded native files were required to match the previously audited official desktop native paths and SHA-256 digests exactly; no native file was compiled, replaced or relabelled.
- **Trackwork:** commit `3bae6dab3578d727fe77912189f4e4f11d7bf1a0`, Gradle 8.14, `test jar reobfJar`. Compiled 103 Trackwork-namespace classes; root bytecode max major 61, no root native entries or direct desktop UI references detected. Existing mandatory VS/Create/Forge/Minecraft requirements remain. This is **1.2.3**, not the separate 1.2.4 recipe.
- Only distinct preparation-version properties and repository-content filtering were applied. The Registrate mirror is queried only for `com.tterrag.registrate`; required dependencies were not removed, replaced with stubs or made optional.
- The first VS attempt [47487976384](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47487976384) failed with HTTP 502 when that mirror was asked for ForgeConfigAPIPort. The scoped repository patch fixed this in the successful retry. Both runs independently compiled Trackwork; their output hashes differ. Byte-identical reproducibility is not claimed.

## Publication boundaries still outstanding

**Trackwork:** the exact 1.2.3 source root [LICENSE.txt](https://github.com/Endalion/trackwork/blob/3bae6dab3578d727fe77912189f4e4f11d7bf1a0/LICENSE.txt) grants MIT terms for code but explicitly excludes `src/main/resources/assets/trackwork`. Its [asset licence](https://github.com/Endalion/trackwork/blob/3bae6dab3578d727fe77912189f4e4f11d7bf1a0/src/main/resources/assets/trackwork/LICENSE-ARR) states All Rights Reserved. No permission to distribute a complete rebuilt asset-containing JAR was obtained. The existing packaging block remains intact.

**VS:** the wrapper's LGPL licence and public source permit wrapper work with corresponding obligations. The build also shades Core/Krunch and other dependencies, including unchanged proprietary desktop native resources. Successful compilation and matching hashes are not themselves a new redistribution licence or completion of corresponding-source/notice review. No full rebuilt binary was staged or published. Contributor discussion in issue 2001 supports LGPL wrapper forks but is not treated as a licence to modify/relicense closed engine code. Distribution review must be completed before a new packaging path is enabled; a later retained build would then be needed for actual delivery.

There is no fake code-only replacement JAR and no stripped-asset mod presented as complete. Source recipes remain separate from existing retained Clockwork/Eureka packages and historical Trackwork receipts.

## Repeating the isolated compilation

Run **Experimental mod source rebuilds** on the current branch, choose **requested-forge**. The matrix builds both exact versions with pinned sources in separate hosted runners. It uploads evidence only and runs no publishing or installation tasks. Recipe: [`requested-forge-builds.json`](../third_party/mods/requested-forge-builds.json). Driver: [`build_requested_forge.py`](../.github/scripts/build_requested_forge.py).

Offline tests: `python3 -m unittest discover -s .github/scripts -p 'test_*.py' -v` — **35 passed** after the build-driver changes. Fixtures test changed native payload rejection, distinct identities, Java-version screening and no Android certification; they do not run an engine.

## Android status unchanged

This completes the requested **source-build attempt with successful compilations**, not the Android port or downloadable JAR delivery. The genuine matching Krunch/Core native source/build/rights and NDK/Bionic work described in [the roadmap](VS-ANDROID-ROADMAP.md) are still required. No JNI load, Forge startup, addon integration, gameplay, Android device, 4K/16K page-size or battery/performance validation was performed. Activation protections remain unchanged.
