# Added server-hosting feature removed

At the user's request, the complete hosting feature added during this session has been removed from the current app:

- No added **Servers** home section, provider buttons, hosting links or provider descriptions.
- No Aternos, MCServerHost or Apect catalog, hosting-specific WebView screen, route, callback/CompositionLocal, navigation policy, help dialog, toolbar or hosting resources.
- Hosting-specific JVM tests and positive-feature wiring checks were removed; the APK pipeline now checks that the feature stays absent with `.github/scripts/verify_no_server_hosting.py`.
- Release notes no longer advertise hosting support.

## Preserved deliberately

Original Minecraft multiplayer, saved join-server cards, server addresses, accounts, worlds, game instances, settings, generic web pages, creator credit remain. The later removal of wow! is documented in WOW-REMOVAL.md. No data-clearing migration, cookie deletion, external provider API call, account deletion or remote server deletion was added. No supplied OAuth credential was used or embedded.

Older preview releases in GitHub history are not deleted or overwritten. Removing this feature from the new APK does not update an already-installed older APK; the user needs the new preview. No website deployment or installed phone app was modified by this source change.

## Validation

Target: **2.11.10-rust-stage1-no-hosting-preview**, code **200075**. The regression checker verifies the absence of hosting source/routes/provider URLs/resources and preserves original multiplayer/join-card, generic web route, credit and wow! wiring. Existing Rust, offline/no-Google, Backup placement and selected JVM regression checks remain in the APK pipeline, along with compilation, native packaging, navigation-linkage and signature checks.

This is removal of the added hosting UI, not deletion of user-owned server data or an Android native-physics port. Physical-device upgrade and navigation testing remain separate from hosted validation.

## Removal preview published

- Version **2.11.10**, code **200075**, commit `24e3c8bfb5d7047b61227554daf23d4537a40b5a`.
- [Run 47595415608](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47595415608): **success**. APK/test job `145911133891` and publish job `145912816618` passed, including the no-hosting regression check, selected remaining JVM tests, compilation, native ABI packaging, navigation linkage and APK signature checks.
- [New universal debug-signed test APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-24e3c8bf/BLauncher-fix-preview-universal-debug.apk), **460,090,291 bytes**. This is a new separate preview release, not a change to an installed phone app or an overwrite of previous releases.
- GitHub release API: asset state `uploaded`, SHA-256 `47a284fc1c02e562b3ac3eaed1cf8be8e3eff0ed04ee76f40efea5237bffd550`. [Checksum file](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-24e3c8bf/SHA256SUMS.txt). Evidence is hosted packaging/signature checks and release metadata, not a local binary re-download or phone upgrade test.
- **35 local offline Python fixture tests passed**, plus removal/wow!/Backup/no-Google/Rust wiring checks. The original multiplayer screen and join-server card files are byte-unchanged from pre-hosting commit `c6a41ff`. No game data, external account or hosted server was deleted.
