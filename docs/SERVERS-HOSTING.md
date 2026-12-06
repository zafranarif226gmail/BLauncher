# Servers inside the BLauncher APK

## Corrected behavior — embedded live websites, not browser-only shortcuts

Home → **Servers** → **Aternos**, **MCServerHost** or **Apect** opens a dedicated in-app WebView dashboard. The home buttons no longer dispatch an external-link event or show raw URL shortcuts. The app loads the selected provider's live website after the user chooses it:

- Aternos: `https://aternos.org/servers/`
- MCServerHost: `https://www.mcserverhost.com/create-free-server`
- Apect: `https://www.apect.net`

The provider brand and HTTPS origin remain visible in the dashboard. Back navigates web history before leaving the screen; Reload dashboard returns to the selected provider. An optional, explicitly labelled browser fallback remains for websites/authentication that reject embedded browsers.

**This does not copy a third-party hosting backend into an APK.** No third-party source, branding assets or scraped HTML snapshot was bundled. Internet and the provider's own account are required. Their systems still handle creation, start/stop, hosting capacity, queues and availability; no server runs on the phone. No accounts or servers were created during development. This is not a hosting API integration or a promise that every provider flow supports WebView.

## Sign-in and credentials

Sign-in forms belong to the live provider website. Normal WebView cookies can retain its session; BLauncher adds no native password fields, token interception, JavaScript bridges, OAuth client-secret storage or automatic sign-in. Google login for launcher accounts remains removed.

Google and other off-provider top-level HTTPS destinations are not loaded as if they were trusted hosting pages: the existing open-link confirmation offers a secure-browser handoff. No user-agent spoofing or bypass of Google's embedded-user-agent restrictions is attempted. Browser/WebView sessions are separate: completing authentication in a browser does not automatically sign in the embedded dashboard. If provider login/CAPTCHA rejects WebView, use that provider in the browser. Popup-only login, uploads/downloads and other unsupported WebView flows may likewise require the fallback; full provider functionality is not certified.

A developer OAuth client secret is neither needed nor appropriate for signing into someone else's hosting service. No supplied Google credential was saved, tested, embedded, sent to a provider, or committed. Exposed credentials should be revoked/rotated by their owner in Google Cloud.

## Security and offline behavior

- Only HTTPS pages on the selected provider's root domain/subdomains stay embedded. Other top-level HTTPS sites require external-link confirmation. Non-HTTPS, local-file/content/app-command schemes, URL credentials and nonstandard ports are blocked.
- File/content access and mixed HTTP content are disabled. Safe Browsing is enabled. TLS/certificate failures are cancelled, never bypassed. There is no native JavaScript interface, file chooser integration, custom user agent, permission grant or geolocation support.
- Third-party cookies and automatic JavaScript popups are disabled. No provider login cookies are copied into a browser. On disposal the page is stopped and destroyed without deleting global WebView data or other accounts.
- The toolbar shows only HTTPS origin, never query strings, login codes or fragments. WebView URLs/errors are not logged by this screen.
- Home and local dashboard controls remain accessible offline; no initial page loads until the screen is visible and connectivity is available. Hidden/offline pages stop loading and pause. Errors, blocked navigation or missing Android System WebView produce explanations and a retry/fallback instead of a deliberate crash.
- The home card does not preload either website. Existing account management, worlds, settings, creator credit, wow! protections and saved join-server cards are unchanged.

## Validation

- `python3 .github/scripts/verify_server_hosting.py`: offline source wiring/security checks, including dedicated home → route → embedded dashboard navigation and no OAuth secret/JS bridge/SSL-bypass wiring.
- `ServerHostsTest`: three exact HTTPS entry points, no embedded URL credentials or tracking query.
- `ServerHostingPolicyTest`: provider/subdomain navigation, external Google/off-provider handling, unsafe scheme/port/credential/malformed URL rejection, toolbar redaction.
- Existing wow!, Rust stage 1, Google-login removal and Backup placement checks stay in the APK pipeline. The launcher remains staged Rust plus Kotlin UI, not a completed Rust rewrite.
- Target preview: `2.11.9-rust-stage1-apect-servers-preview`, code `200074`. A separate debug-signed preview is built/published only after compilation, selected JVM regressions, packaging, native ABI, navigation-linkage and signature checks. Earlier releases are not overwritten.

Physical-device rendering, Android WebView availability, provider login/CAPTCHA and server creation/joining still require device/provider testing. No bypass or guaranteed compatibility is claimed.

## Previous browser-only preview

Version 2.11.6 / code 200071, commit `31b94a88`, [run 47587314660](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47587314660), was successfully built but contained the rejected browser-only approach. Its release remains available as history, not as evidence for the new embedded dashboard. Do not label that older APK as containing this correction.

## Corrected embedded preview: published successfully

- Version **2.11.7**, code **200072**, build commit `75b0f0193d3d6b0ab1adf9e5230833ac9649602d`.
- [Run 47590567497](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47590567497): **success**; [APK/test job 145895723837](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47590567497/job/145895723837) and publish job `145897845362` passed. Selected JVM regressions include both host-list and navigation-policy tests. Compilation, source wiring/security checks, Rust tests/lint, all native ABIs, navigation linkage and APK signature checks passed.
- [Separate preview release](https://github.com/zafranarif226gmail/BLauncher/releases/tag/fix-preview-75b0f019).
- [Corrected universal debug-signed APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-75b0f019/BLauncher-fix-preview-universal-debug.apk): **460,123,215 bytes**, approximately 460 MB.
- [SHA256SUMS.txt](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-75b0f019/SHA256SUMS.txt). GitHub release-asset API reports APK SHA-256 `c73e6aeae0cd41e97889cd97fd86a2b6744a0a68f2223daa667fe15f8b39c41a`, state `uploaded`. This is hosted packaging/signature evidence plus release metadata, not a sandbox re-download or a phone/provider test.
- **35 offline Python fixture tests passed** locally alongside server-hosting, wow!, Backup, Rust and Google-login-removal source checks.
- Earlier run `47590473329` was intentionally cancelled before publication to add the page-start origin guard covering navigation paths not caught by clicked-link interception; it is not a successful release build.

No supplied OAuth credential was used or embedded. No website deployment, provider account, server, Minecraft instance or world was changed. Provider rendering/login/CAPTCHA, browser fallback and gameplay joining remain untested on a physical Android device.

## Expanded page layout (2.11.8)

Opening a host now gives its live page all remaining content space below one compact toolbar. The previous always-visible sign-in warning and multi-row header are removed. Provider name/origin, Reload and a three-dot menu remain; Back, optional browser fallback and opt-in **Sign-in help** are in that menu. Home text is shorter too. Help appears only after a deliberate menu selection, not automatically on opening a host.

Actual offline/load/security errors still appear only when relevant. HTTPS/domain restrictions, TLS cancellation, Safe Browsing, disabled local-file access and credential handling are unchanged. This is a layout change, not a sign-in bypass or third-party website modification. Native launcher navigation remains available. The wiring verifier checks that the notice is only inside the opt-in dialog and that the WebView retains all remaining layout weight.

### Expanded layout preview published

- Version **2.11.8**, code **200073**, build commit `b2a748077a42fcde2cf1a3ae8c43c0145dae2bef`.
- [Run 47591958243](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47591958243): **success**. APK/test job `145900160779` and publish job `145901994324` passed, including selected JVM regressions, the expanded-layout source check, compilation, native ABI packaging, navigation linkage and APK signature checks.
- [New test APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b2a74807/BLauncher-fix-preview-universal-debug.apk), **460,128,483 bytes**, separate debug-signed preview; earlier releases unchanged.
- GitHub release API: asset state `uploaded`, SHA-256 `d91c1cfefdf302855c50519598ddaddff052b53e59c1337b40a0bb99d4f90d76`. [Published checksum file](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b2a74807/SHA256SUMS.txt). This is hosted build/signature evidence and release metadata, not a local binary re-download.
- **35 local offline Python fixture tests passed**, along with server-hosting, wow!, Backup, Google-login-removal and Rust wiring checks. Physical-device visual sizing, font scaling and provider login still require phone testing. No website, provider account, server, world, instance or stored credential was changed.

## Third provider: Apect (2.11.9)

Added **Apect** at the exact requested address `https://www.apect.net` as the third home → Servers option. It reuses the expanded in-app dashboard, compact toolbar and opt-in help without adding a persistent warning. The navigation policy derives its boundary from `apect.net`; root/subdomain HTTPS pages stay inside, lookalike/other domains require external confirmation and unsafe schemes/credentials/ports remain blocked. New JVM fixtures cover that boundary and the three-provider list. No API credentials, accounts or server records were added, and no promise of provider login, availability or WebView support is made.

### Apect preview published

- Version **2.11.9**, code **200074**, build commit `7db21eb8757932ac1b8e0829cbec02490c8d151c`.
- [Run 47592768439](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47592768439): **success**; APK/test job `145902718211` and publish job `145904711729` passed. Selected JVM regressions include the three-provider list and Apect navigation boundary; compilation, source wiring, native ABI packaging, navigation linkage and APK signature checks passed.
- [New universal test APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-7db21eb8/BLauncher-fix-preview-universal-debug.apk), **460,128,347 bytes**. Separate debug-signed preview; previous releases unchanged.
- GitHub release API reports state `uploaded`, SHA-256 `d60e2fd504dfee746f35024fe547ca75d27c4257a7e351e2ccdb63900c18929a`. [Checksum file](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-7db21eb8/SHA256SUMS.txt). This is hosted packaging/signature evidence and release metadata, not a local binary re-download.
- **35 local offline Python fixture tests passed** plus hosting/wow!/Backup/no-Google/Rust wiring checks. Apect rendering, redirects, login/CAPTCHA and hosting functionality still require physical-device/provider testing. No account, server, world, instance, stored credential or website deployment was changed.
