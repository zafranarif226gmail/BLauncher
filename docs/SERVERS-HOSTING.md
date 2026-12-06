# Added server-hosting feature removed

At the user's request, the complete hosting feature added during this session has been removed from the current app:

- No added **Servers** home section, provider buttons, hosting links or provider descriptions.
- No Aternos, MCServerHost or Apect catalog, hosting-specific WebView screen, route, callback/CompositionLocal, navigation policy, help dialog, toolbar or hosting resources.
- Hosting-specific JVM tests and positive-feature wiring checks were removed; the APK pipeline now checks that the feature stays absent with `.github/scripts/verify_no_server_hosting.py`.
- Release notes no longer advertise hosting support.

## Preserved deliberately

Original Minecraft multiplayer, saved join-server cards, server addresses, accounts, worlds, game instances, settings, generic web pages, creator credit, wow! and its native activation safeguards remain. No data-clearing migration, cookie deletion, external provider API call, account deletion or remote server deletion was added. No supplied OAuth credential was used or embedded.

Older preview releases in GitHub history are not deleted or overwritten. Removing this feature from the new APK does not update an already-installed older APK; the user needs the new preview. No website deployment or installed phone app was modified by this source change.

## Validation

Target: **2.11.10-rust-stage1-no-hosting-preview**, code **200075**. The regression checker verifies the absence of hosting source/routes/provider URLs/resources and preserves original multiplayer/join-card, generic web route, credit and wow! wiring. Existing Rust, offline/no-Google, Backup placement, wow! and selected JVM regression checks remain in the APK pipeline, along with compilation, native packaging, navigation-linkage and signature checks.

This is removal of the added hosting UI, not deletion of user-owned server data or an Android native-physics port. Physical-device upgrade and navigation testing remain separate from hosted validation.
