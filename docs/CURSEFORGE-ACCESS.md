# Current status — 2.10.7 browser fallback

Native CurseForge API search is **still blocked by missing authorized credentials**.
An APK rebuild, browser button or passing unit tests cannot grant API access.
No external key was copied, no proxy added and no authorization bypass attempted.

The authorization-error screen now offers **Open CurseForge website** explicitly.
It opens HTTPS www.curseforge.com in an external browser, preserves the search
query safely through URL encoding, and selects mods/modpacks/resource packs/worlds/
shaders as appropriate. No key is sent. Browser-launch failure is shown without a
crash. This is manual website browsing, not repaired in-app API search or automatic
mod installation. No downloaded page is parsed or treated as an API response.
The user chooses a compatible Java Edition game version/loader file. Existing
modpack ZIP import and local mod management remain available. Author download
permissions, website challenges and browser availability still apply.

The existing Modrinth alternative and authorized-key settings are retained. The
native search retry remains available for users who configure a legitimate key.
Two new URL regression tests join the existing official-host/auth classification
tests. Physical-phone/browser interactions remain unverified.

The GitHub connection can build/publish but cannot list/manage Actions secrets
(403 Resource not accessible by integration). To enable native CurseForge search,
the publisher must obtain an approved key through CurseForge and configure it in
repository Actions secret CURSEFORGE_API_KEY, or use the existing encrypted local
key field in Settings → Other → CurseForge API access. Never paste keys in chat.
The hosted CI credential probe reports access independently of build success.

---

## Current build and publication

- Source: `b8b5f3e876f79672fe1d0d2a25916492b23c8a59`.
- Hosted CI: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47340432145 **SUCCESS**.
- Version 2.10.7-curseforge-browser-preview / code 200063.
- APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-b8b5f3e8/BLauncher-fix-preview-universal-debug.apk
- API probe: **missing-key**. Native CurseForge API access is not fixed.
- Regression tests, APK assembly, video/ABI packaging, signature and targeted
  linkage checks passed. No physical-phone or live browser-fallback verification.

## Historical 2.9.3 implementation and verification

# CurseForge 403 search error

The affected-phone screenshot shows the official CurseForge search rejecting a
request with HTTP 403. This is an API authorization problem, not an intro-video
failure. A 403 by itself does not establish whether a key is missing, invalid,
revoked, restricted, or whether a service policy is denying the request.

## Changes in 2.9.3-curseforge-preview

- Official CurseForge JSON calls detect a missing build credential locally,
  without sending an anonymous request that can only fail authorization.
- Official API 401/403 responses become a dedicated authorization error, not the
  generic "tap to retry" search failure. Other providers, download-CDN denials,
  rate limits, missing files and server errors are not mislabeled as key errors.
- The search error explains the publisher configuration requirement and offers
  an explicit **Search on Modrinth instead** action. This changes the visible
  selected provider and saves it through the normal provider-change callback.
  It preserves the search name/game version, clears provider-specific categories
  and loaders, and starts from page zero. This is not a claim that the catalogues
  or project IDs are interchangeable; there is no silent provider substitution.
- Credential values from environment, local files and Gradle properties are
  trimmed; empty environment variables no longer mask valid local configuration.
- The API key is sent only to HTTPS api.curseforge.com on its standard port.
  A network interceptor rechecks redirects and strips x-api-key from CDN, mirror,
  HTTP and other-host requests. Redundant Ktor header injection is removed.
- CI probes the official search endpoint using the configured project secret.
  It reports only status, not keys, response bodies or request headers. Missing
  configuration remains explicit rather than being presented as working access.
- Five regression tests cover official-host restrictions, missing configuration,
  other-provider operation and authorization status classification.

## Enabling actual official CurseForge access

The project publisher needs a legitimate CurseForge API credential authorized
for this application. Store it in the repository's Actions secret named
`CURSEFORGE_API_KEY` (or the documented ignored local build configuration), then
build a new APK. Do not paste credentials into chat or commit them to source.
If the live probe reports `rejected`, verify the key's validity and application
permissions with CurseForge. Merely rebuilding or repeatedly retrying cannot
repair revoked/unauthorized access. The UI recovery does not bypass access
controls, use someone else's key, or reroute official requests through a proxy.

Until official access is configured, the existing APK also allows a manual
workaround: Download → Target Platform → Modrinth. Availability differs by
project; this does not repair CurseForge-only mods or modpacks.

## Verification scope

The hosted APK workflow runs regression tests, packages all three intro videos
and four native ABIs, verifies the APK signature and targeted DEX linkage, and
publishes only if those checks pass. The credential probe's result is a separate
status: a passing APK build does **not** mean CurseForge authorized it.
Physical-device navigation, video playback and game testing remain required.

## Result for this delivery

- CI: https://github.com/zafranarif226gmail/BLauncher/actions/runs/47273957914
- Source: 60eb08e00c9262b97cc81034ee7d36e9c3476e01.
- Status: build, regression tests, packaged videos/ABIs, signature and targeted
  linkage checks **passed**; public preview published.
- Credential probe: **missing-key**. There is no configured CurseForge API key in
  this build. Official CurseForge access is therefore **not restored**.
- APK: https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-60eb08e0/BLauncher-fix-preview-universal-debug.apk
- Size: 458,698,974 bytes; version code 200053.
- The existing website/ZIP remain pinned to the previously verified 2.9.2 intro
  preview; this delivery's newer authorization-handling APK is linked above.
