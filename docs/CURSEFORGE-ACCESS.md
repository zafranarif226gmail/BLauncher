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
