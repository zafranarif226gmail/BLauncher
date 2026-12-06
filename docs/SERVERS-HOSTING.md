# Servers on the BLauncher home menu

The home menu now has a **Servers** section below the existing creator credit / wow! card:

- **Open Aternos** → `https://aternos.org/servers/`
- **Open MCServerHost** → `https://www.mcserverhost.com/create-free-server`

The links use the existing launcher open-link confirmation (including Cancel and Copy), then open the Android browser. Account creation, authentication, server creation/start/stop and any provider queues or limits stay on the provider's website. This is not an API integration, embedded login, or local Minecraft server running inside BLauncher. No hosting account or server was created during development.

The section explains how to copy a running server's address and join from Minecraft Java Edition's Multiplayer menu. It does not automatically provision mods or resolve Android native-physics compatibility. Existing home join-server cards, accounts, worlds, settings, credits and wow! installation protections are unchanged.

## Offline and privacy

The home menu and provider URLs render locally without fetching provider metadata. When the existing connectivity monitor reports offline, the website-opening buttons are disabled with an explanation; the URLs remain selectable/copyable and other offline launcher features are unaffected. No polling, auto-open, provider API credentials, hosting passwords or WebView were added. The normal browser handles provider authentication and cookies.

## Validation

- `python3 .github/scripts/verify_server_hosting.py`: offline source wiring checks covering home placement, both exact URLs, offline behavior and the existing browser confirmation path.
- `ServerHostsTest`: JVM fixtures covering the two requested services, exact destination paths, HTTPS and absence of embedded credentials/tracking queries.
- Existing wow!, Rust stage 1, Google-login removal and Backup placement checks remain in the APK pipeline.
- Target preview: version `2.11.6-rust-stage1-servers-preview`, code `200071`. The hosted APK workflow runs the new tests alongside existing regression tests, compilation, packaging, native ABI, navigation-linkage and signature checks before publishing a separate preview release. This does not overwrite the previous APK release.

Physical-device layout, browser launch, provider login/CAPTCHA, account creation, hosting and Minecraft joining still need device/provider testing. Links are not promises of uptime, pricing, software support or successful server provisioning.

## Published preview and build evidence

- **2.11.6**, code **200071**, driver commit `31b94a88e4bd6986f098d6f8bd3aae8269eb82cb`.
- [Hosted run 47587314660](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47587314660): **success**. APK build/test job `145885281125` and publish job `145887341117` both passed. The selected JVM regression suite includes `ServerHostsTest`; source wiring, Rust tests/lint, native ABI packaging, navigation linkage and APK signature verification also passed.
- [Separate preview release](https://github.com/zafranarif226gmail/BLauncher/releases/tag/fix-preview-31b94a88) (previous release unchanged).
- [Universal debug-signed test APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-31b94a88/BLauncher-fix-preview-universal-debug.apk), **460,097,051 bytes** (about 460 MB).
- [SHA256SUMS.txt](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-31b94a88/SHA256SUMS.txt). GitHub release-asset API reports APK SHA-256 `e8b98b0fc965045999e5ec28213aac6ea8ab554449e62ed007f6928c62fd4f6d`, asset state `uploaded`. This is hosted packaging/signature evidence and release metadata, not a sandbox re-download or physical-device test.
- **35 offline Python fixture tests passed** locally, plus the server-hosting/wow!/Backup/Rust/no-Google source checks.

This remains a debug-signed preview, not a production-signed release or a claim that hosting providers were logged into or tested on a phone. No website deployment, account, Minecraft instance or world changes were made for this feature.
