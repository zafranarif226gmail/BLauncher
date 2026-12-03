# BLauncher Dropbox backup setup

BLauncher uses Dropbox OAuth 2 with PKCE and the Dropbox API v2. Every user signs in to their own Dropbox account. The app uses only the Dropbox **App Folder**; it does not need a Dropbox app secret or an Arena Dropbox connector token.

## Dropbox developer app

Create a Dropbox API app in the Dropbox App Console with:

- **Scoped access**
- **App Folder** access (not Full Dropbox)
- OAuth 2 redirect URI: `db-<APP_KEY>://2/token` (replace `<APP_KEY>` with the app's key)
- These scopes enabled in the app's Permissions tab:
  - `account_info.read`
  - `files.metadata.read`
  - `files.content.read`
  - `files.content.write`

The Android client uses authorization-code + PKCE and requests offline access so it can refresh its own session. Do not put a Dropbox app secret, access token, refresh token, or the Arena connector token in the APK or source tree. The Dropbox app key is a public client identifier (not a secret) and the current key is the default for reproducible CI builds; local files, Gradle properties, or the `DROPBOX_APP_KEY` environment variable can override it.

For app distribution, check Dropbox's current app-mode and production-access requirements. A developer app in development mode may be limited to its test users.

## Configure an Android build

Use either an environment variable:

```sh
DROPBOX_APP_KEY="<APP_KEY>" ./gradlew :ZalithLauncher:assembleDebug
```

or place the public app key by itself in the ignored repository-root file `.dropbox_app_key.txt`. Never store an app secret or user token there.

The redirect URI is derived from the configured app key and must exactly match the value registered in Dropbox. The manifest uses the same app-key-specific URI scheme.

## Snapshot layout and behavior

The app writes only under its Dropbox App Folder, in `/BLauncher/`:

- `objects/<sha256>`: immutable, content-addressed file data, reused between revisions in the same Dropbox account
- `manifests/<snapshot-id>.json`: full file list, checksums, and restore metadata
- `snapshots/<snapshot-id>.json`: small summary written last; it marks a complete revision

Large file data uses Dropbox upload sessions. Restore validates the manifest and every downloaded file's size and SHA-256 before replacing it. Files absent from the snapshot are left alone. Launcher MMKV settings are staged and require an app restart. Old snapshots are not automatically pruned, so monitor available Dropbox space and remove old revisions from the App Folder only if you understand that they will no longer appear in BLauncher.

Settings → Cloud backup also offers **Create & download offline backup**. It uses the same protected file scan and writes the files plus a SHA-256 manifest into a ZIP through Android's save-file picker. This works without Dropbox configuration, sign-in, or internet access. The archive is not encrypted; choose a private destination and keep it secure.

The scanner includes launcher-private files, MMKV settings, installed Java runtimes/runtime mods, configured game directories, and control layouts. It skips caches, logs, temporary files, common credential names, keystores, and `.env` files. Minecraft/Microsoft account tokens and auth-server passwords are outside the scanned roots. Game or mod configuration files may still contain sensitive information.

BLauncher does not provide end-to-end encryption: Dropbox and anyone with authorized access to the Dropbox account can access stored backup contents. Keep Minecraft closed during scanning/restores and keep BLauncher open during large transfers.
