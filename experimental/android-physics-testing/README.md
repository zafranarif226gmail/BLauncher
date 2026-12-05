# Inactive Android physics testing quarantine

**NOT a game instance. NO activation permitted.** This directory is outside launcher instances and has no `mods/` directory, game/version registration, native library path or launch command. Creating it does not install any mod.

Target for future tests: Android 11+ / API 30, arm64-v8a, Minecraft 1.20.1, Forge 47.4.2, Android Java 17. Valkyrien Skies/Krunch Android compatibility and real runtime evidence are still required before an activation proposal.

- `manifest.json`: exact identities of requested rebuilt Clockwork, Eureka and Trackwork **1.2.3**. A historical hash does not make a missing JAR downloadable.
- `originals/`: reserved for unchanged original download copies. **No local JAR is claimed present.** This sandbox cannot fetch GitHub Actions' blob-storage redirects. GitHub verification downloads original retained Clockwork/Eureka bundles into an independent hosted quarantine instead.
- `reports/`: optional local verification output only, ignored by Git. Committed receipts belong in `docs/REBUILT-JAR-VERIFICATION.*`.
- `scratch/`: reserved for disposable future copies, never original JARs or live worlds. No runtime test is implemented or authorized by this directory.

## Original-file policy

Do not edit, repackage, rename to a different version, substitute, merge into a game, execute or overwrite original JARs. Hash original bytes before/after inspection. Inspection reads ZIPs in memory and does not extract or run classes/natives. Any future modified candidate uses a new filename/directory with a new hash and provenance; leave originals untouched.

Do not put account exports, provider credentials, personal backups or existing worlds here. Do not run any mod merely because Forge metadata accepts a version. Keep BLauncher's existing native and instance protections intact.

## Known retrieval limitation

- Clockwork and Eureka rebuilt bundles are retained in GitHub Actions; manifest links identify the actual bundles, not raw permanent `.jar` release assets. Extract the ZIP to obtain its JAR while retaining included notices/provenance.
- The successful Trackwork 1.2.3 run uploaded only a ~3-KiB report artifact. The actual rebuilt JAR was not retained. Its historical output identity is recorded, but it cannot be downloaded from that report. Complete binary redistribution also needs its ARR asset permissions resolved. A future rebuild is a **new** artifact, not recovery of the old exact bytes.

No files under a working installation, existing APK or world are modified by this setup.

Fresh hosted verification results: [REBUILT-JAR-VERIFICATION.md](../../docs/REBUILT-JAR-VERIFICATION.md). Port contract progress: [VS-JNI-CONTRACT.json](../../docs/VS-JNI-CONTRACT.json). These are evidence, never activation receipts.
