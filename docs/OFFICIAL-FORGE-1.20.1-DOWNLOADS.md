# Verified official Forge 1.20.1 JAR links

**These are the authors' unmodified official files, NOT BLauncher rebuilds or Android ports.** These links are provided instead of rehosting restricted assets. There is no bundled modpack or automatic installation. Independently latest versions have not been tested together or on the user's phone. **Valkyrien Skies 2.4.11 contains desktop/glibc native physics; do not use these links to bypass the Android activation gate.**

Each linked file was downloaded by the hosted verification job and matched its Modrinth SHA-512 and exact size. ZIP integrity and Forge mod/provider metadata were checked. No native library or game code was executed. Source rebuild results remain separate in [MOD-FORGE-DOWNLOADS.md](MOD-FORGE-DOWNLOADS.md).

| Mod / library | Official version | Direct author-hosted JAR |
| --- | --- | --- |
| Create | mc1.20.1-6.0.8 | [create-1.20.1-6.0.8.jar](https://cdn.modrinth.com/data/LNytGWDc/versions/8amzvn9x/create-1.20.1-6.0.8.jar) |
| Clockwork | 1.20.1-forge-0.5.7.2 | [clockwork-0.5.7.2.jar](https://cdn.modrinth.com/data/84USeAvk/versions/59xsEihl/clockwork-0.5.7.2.jar) |
| Trackwork | 1.20.1-1.2.3 | [trackwork-1.20.1-1.2.3.jar](https://cdn.modrinth.com/data/FXDpZRJG/versions/i5GpwEF8/trackwork-1.20.1-1.2.3.jar) |
| Valkyrien Skies | 1.20.1-forge-2.4.11 | [valkyrienskies-120-2.4.11.jar](https://cdn.modrinth.com/data/V5ujR2yw/versions/pOkdwuUh/valkyrienskies-120-2.4.11.jar) |
| Eureka Ships | 1.20.1-forge-1.6.4 | [eureka-1201-1.6.4.jar](https://cdn.modrinth.com/data/EO8aSHxh/versions/J1B6BA08/eureka-1201-1.6.4.jar) |
| Architectury API | 9.2.14+forge | [architectury-9.2.14-forge.jar](https://cdn.modrinth.com/data/lhGA9TYQ/versions/1MKTLiiG/architectury-9.2.14-forge.jar) |
| Kotlin for Forge | 4.12.0 | [kotlinforforge-4.12.0-all.jar](https://cdn.modrinth.com/data/ordsPcFz/versions/Zsh14XeQ/kotlinforforge-4.12.0-all.jar) |
| Kelvin (Clockwork dependency) | 1.20.1-0.5.2-forge | [kelvin-1.20.1-0.5.2.jar](https://cdn.modrinth.com/data/dJYaD0al/versions/ksuir4gC/kelvin-1.20.1-0.5.2.jar) |

## Important distinctions

- **Clockwork:** the official original above is not the AWT-removal rebuild. Do not place both versions in one mods directory. The preparation build has a distinct version label, separate provenance and a separate download only after packaging passes.
- **Trackwork:** 1.2.3 is the latest stable official Forge 1.20.1 file returned by the checked Modrinth catalog. Source tag `release.1.2.4` exists and compiled in the earlier source experiment, but its complete rebuilt JAR is not redistributed because the assets are ARR. Do not rename the official 1.2.3 file or claim it is 1.2.4.
- **Create:** this is official 6.0.8, not a new custom rebuild. MIT code does not imply blanket permission to repackage all assets; linking to the author publication does not rehost them.
- **Valkyrien Skies:** official 2.4.11 is the same release already audited. Its working Android native engine/source remains unresolved. It is **not** a repaired Android build and is not activated by this work.
- **Eureka:** the official JAR above is distinct from the earlier preparation build. Use only one variant, not both.
- **Dependencies:** the latest official Architectury/Kotlin support files are included as links, and Kelvin 0.5.2 is the **exact required catalog pin** observed in official Clockwork version `59xsEihl`. Kotlin for Forge is a Forge language-provider/container rather than a root mod; the verifier records its service/JarJar metadata without requiring a nonexistent root `mods.toml`. This is still not a complete resolved or tested dependency set. Some runtime/build requirements differ, and metadata alone cannot establish integrated compatibility.

## Evidence and reproduction

Successful [run 47485077177, job 145564737572](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47485077177/job/145564737572), driver `fd3f8927e8256fb2874caf42c54016f371c4453e`. All eight files passed hosted download SHA-512/size verification. Full official filenames, hashes, byte sizes, catalog dependencies, observed Forge metadata and root native entries are retained in [OFFICIAL-FORGE-1.20.1-DOWNLOADS.json](OFFICIAL-FORGE-1.20.1-DOWNLOADS.json).

The preceding seven-file run 47484774849 succeeded. Initial run 47484701228 failed only because the original verifier treated Kotlin for Forge as a root mod; the container-specific check was corrected, not an Android/JNI check bypassed.

Re-run link verification from the active branch:

```sh
gh workflow run mod-source-rebuild.yml --ref arena/3d10ec35-blauncher -f mod=official-links
```

This mode performs **no source compilation**, installation or JAR redistribution. It retains links/reports only for 14 days; the direct JAR URLs point to Modrinth's official CDN. It is separate from Clockwork's actual source build. Public source/build scripts contain no provider/launcher credentials.
