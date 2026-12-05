# Current status — 2.11.4 project credential configured; official search authorized

The user configured `CURSEFORGE_API_KEY` privately in repository Actions secrets.
No credential was copied into source, chat replies or verification output.
[Hosted run 47452596145](https://github.com/zafranarif226gmail/BLauncher/actions/runs/47452596145)
**SUCCESS**, dispatched with `publish=true` and `require_curseforge_access=true`.
The official Minecraft search endpoint returned HTTP 200 with a JSON `data` array.
The sanitized result is [CURSEFORGE-VERIFICATION.json](CURSEFORGE-VERIFICATION.json).

Source: `6fed52031b43d1141bc8f54977b8d865fe678b56`.
Version `2.11.4-rust-stage1-curseforge-preview` / code `200069`.
[Public experimental APK](https://github.com/zafranarif226gmail/BLauncher/releases/download/fix-preview-6fed5203/BLauncher-fix-preview-universal-debug.apk)
— **460,082,503 bytes**; GitHub asset SHA-256
`d5cf81b97ce3b49c490195969c4770dc1c14e117715d0da05df7a3ea394c00f7`.

## Integration and verification boundary

- Existing Gradle `getKeyFromLocal` reads the Actions environment, and BuildKeys
  provides `CURSEFORGE_API` to the application's existing official API client.
  The key is not added as a plaintext source constant or ignored local key file.
- The default credential is now configured for this APK; players should not need
  their own developer account/key. Phone runtime execution remains unverified.
- A locally saved key takes precedence. **Settings → Other → CurseForge API
  access → Remove saved key** returns to the built-in configuration if an old
  local key is causing rejection. Account/world data is not affected.
- The new optional required-access workflow gate fails closed on missing/rejected/
  malformed/unverified responses. Ordinary non-CurseForge builds may still run
  without a credential; they must not be described as API-authorized releases.
- The probe rejects redirects, validates inputs, bounds responses and never prints
  credentials, request headers, response bodies or raw exception messages. Four
  offline regression tests pass, including strict/optional gate behavior.
- Build/tests also passed Rust/JNI/native FPS, preserved-feature regressions,
  actual Forge/mod downloads, four ABI/video packaging and APK linkage/signature.
- HTTP authorization is **not** independent authentication of an approval email
  or confirmation of legal/distribution terms. Approval is user-reported; the
  publisher remains responsible for permitted APK distribution. An embedded key
  remains extractable regardless of build-time obfuscation or Actions Secrets.
- This check demonstrates official search access from CI, **not** every author's
  download permission, actual phone searches/downloads, or physical gameplay.
- wow!'s desktop Krunch physics/native blocker remains unchanged. API credentials
  cannot provide an Android physics port or an FPS gain; the negative native
  activation check still passed. See [WOW-INSTALLER.md](WOW-INSTALLER.md).
- The public download website/ZIP were not updated. Use the direct APK above.

---

# Historical status — 2.10.7 browser fallback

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

## Historical 2.10.7 build and publication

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
