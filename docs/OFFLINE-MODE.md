# Automatic offline mode (2.10.2 preview)

- Source: `f62225c3ae398540d2693f0ce3ee5e0ee3607bfa`; version code `200058`.
- [Successful Android build/test/release run](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47306475758).
- [Public preview APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-f62225c3/BLauncher-fix-preview-universal-debug.apk), 458,872,198 bytes.
- [Published checksum file](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-f62225c3/SHA256SUMS.txt).

BLauncher now uses Android's default-network capabilities to select online/offline behavior automatically. A network must have both `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`. A Wi-Fi icon alone is not proof of internet; captive portals and Wi-Fi without upstream connectivity count as offline. VPN/Ethernet/mobile connections are not excluded by transport type. No third-party ping, extra account or manual mode switch is required.

## Without internet

- The bundled startup video still plays, if enabled. After it finishes/is skipped, startup bypasses Google sign-in automatically, even when a Google session has not yet been checked.
- An **Offline mode** banner appears across the main launcher screens.
- Settings, local account/profile management, local files, installed worlds/mods and encrypted local ZIP export/import remain available.
- Installed games use the launcher's existing offline-account path for saved non-local profiles. Offline mode does not add ownership, create an online entitlement or turn a local account into a Microsoft account. New online account sign-in and account refresh need internet.
- Online repair/integrity-download tasks are not scheduled on offline launch. Required game files, assets, libraries, runtime and renderer must already be installed. Missing files cannot be downloaded or repaired offline. Mod-specific online services, public servers and multiplayer authentication can still require internet.
- Startup update checks and sponsor fetches are skipped. Google/cloud controls in Backup settings are disabled while local ZIP operations stay enabled.
- Common Ktor/OkHttp API/image/download clients and the Supabase backup client reject new external requests before DNS/socket timeouts with an offline message. Loopback game bridges remain usable. Retry handlers do not repeatedly retry known offline failures.
- No files are uploaded automatically. A failed/partial cloud upload never removes its completed local ZIP.

## When internet returns

Android network callbacks update the state and remove the banner without restarting the launcher. Online controls become available again. An offline startup already dismissed does **not** suddenly reopen Google sign-in; use Settings → Other → Backup to sign in. Reconnection does not automatically retry interrupted downloads/uploads or start backup uploads. Offline account launch flags are recomputed for the next game launch, so online launches do not remain stuck in the offline-account path.

This is launcher behavior, not a network firewall for Minecraft, mods, external browsers, file-provider apps or plugins. Requests already in flight at connection loss may still take their normal cancellation/timeout path. Android validation can also be unavailable on restricted/custom networks even if a particular site is reachable. A failed individual server request on an otherwise validated connection does not falsely mark the whole device offline.

## Implementation and validation

`ConnectivityStatus` is initialized before normal startup consumers, monitors the default network for the process lifetime and refreshes on activity resume. It is not initialized in the isolated backup recovery process. `isNetworkAvailable` now uses actual validated connectivity rather than a Wi-Fi/mobile transport check.

`OfflinePolicyTest` covers capability combinations, captive/no-upstream networks, reconnection, loopback boundaries, existing-account offline launch and online-repair decisions. `OfflineModeInterceptorTest` checks rejection before DNS, working local loopback requests and a new request after reconnection with no automatic replay. `StartupSignInPolicyTest` covers offline video/login ordering, bypass without waiting for sessions, and no surprise prompt after reconnection. These are included with the existing security/backup tests in hosted APK CI.

Physical-device airplane-mode, Wi-Fi-without-internet, captive-portal, VPN, connection-loss-during-OAuth/upload and installed-game-launch tests remain required. Offline mode cannot guarantee that every installed game/mod works without its own online services.
