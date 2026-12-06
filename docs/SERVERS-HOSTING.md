# Servers inside the BLauncher APK

## Corrected behavior — embedded live websites, not browser-only shortcuts

Home → **Servers** → **Aternos** or **MCServerHost** opens a dedicated in-app WebView dashboard. The home buttons no longer dispatch an external-link event or show raw URL shortcuts. The app loads the selected provider's live website after the user chooses it:

- Aternos: `https://aternos.org/servers/`
- MCServerHost: `https://www.mcserverhost.com/create-free-server`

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
- `ServerHostsTest`: two exact HTTPS entry points, no embedded URL credentials or tracking query.
- `ServerHostingPolicyTest`: provider/subdomain navigation, external Google/off-provider handling, unsafe scheme/port/credential/malformed URL rejection, toolbar redaction.
- Existing wow!, Rust stage 1, Google-login removal and Backup placement checks stay in the APK pipeline. The launcher remains staged Rust plus Kotlin UI, not a completed Rust rewrite.
- Target preview: `2.11.7-rust-stage1-embedded-servers-preview`, code `200072`. A separate debug-signed preview is built/published only after compilation, selected JVM regressions, packaging, native ABI, navigation-linkage and signature checks. Earlier releases are not overwritten.

Physical-device rendering, Android WebView availability, provider login/CAPTCHA and server creation/joining still require device/provider testing. No bypass or guaranteed compatibility is claimed.

## Previous browser-only preview

Version 2.11.6 / code 200071, commit `31b94a88`, [run 47587314660](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47587314660), was successfully built but contained the rejected browser-only approach. Its release remains available as history, not as evidence for the new embedded dashboard. Do not label that older APK as containing this correction.
