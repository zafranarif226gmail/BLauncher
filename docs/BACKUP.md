# Encrypted full backups — preview 2.10.0

## Startup Google sign-in (2.10.1 preview)

On a fresh launcher start, the enabled BLauncher startup clip plays first. Completion,
Skip, Back, a playback error or the existing timeout advances to an optional Google
backup sign-in screen. With startup video disabled, the sign-in screen appears directly.
An already saved Google backup session skips the sign-in prompt after the video.

**Continue with Google** opens the existing Supabase PKCE browser flow only after a
tap. Returning from successful authentication closes the prompt without replaying the
video. **Not now — use offline** (or Back) continues to the launcher without uploading
anything. Cancellation, network failure and an unavailable Google provider never lock
users out. A signed-out user is offered sign-in again on the next fresh startup; rotation
and browser return preserve the current video/dismissal state. Backup login remains
separate from Minecraft accounts and does not enable automatic uploads.

Automated `StartupSignInPolicyTest` covers ordering, disabled/skipped video, saved
sessions, OAuth completion, failure/retry and offline dismissal. Real-device browser
handoff, return navigation and video/sign-in UI still need device testing.

## Backup setting location (2.10.4 preview)

Open **Settings → Other**. The **Backup** card sits immediately below the linked
creator credit. It opens the existing full Backup screen; Backup is no longer a
separate sidebar category. Other stays selected while viewing Backup, and Back
returns to Other. Existing saved backups and account settings are unchanged.

## User flow

1. Close Minecraft and finish launcher downloads/tasks.
2. Open **Settings → Other → Backup**, enter and confirm a password of at least 12 characters, then **Create full encrypted backup**.
3. **Download backup (.zip)** exports through Android's document provider. **Save to my Dropbox / share ZIP** opens an installed Dropbox app or the Android chooser. Finish saving in that app and check its synchronization status. BLauncher does not claim to verify another app's upload.
4. Keep the ZIP and password somewhere safe. The password cannot be recovered. Completed local copies survive cloud errors but are removed by Android if the app is uninstalled or its data is cleared.
5. To restore, enter the original password, choose **Download from backup (.zip)** and confirm replacement. ZArchiver is preferred only if installed and able to handle ZIP selection; otherwise the standard Android picker opens. Nothing installs ZArchiver silently.
6. BLauncher decrypts and verifies all files into private staging before changing live data. Fully close/reopen the launcher. A separate recovery process stops the original launcher/file-manager processes, refuses recovery with a running game/JVM, installs the staged data, and asks you to close/reopen again. Check your worlds and profiles before deleting the source ZIP.

Only completed backups can restore data. Changes lost in a crash before a backup completed cannot be recreated. This format is a ZIP container holding encrypted entries, **not** a conventional ZipCrypto/WinZip AES archive; restore it with BLauncher, not an ordinary ZIP extractor.

## Coverage and exclusions

- App files, private component files, runtime-mod files, app-owned external data, shared preferences, accessible custom game paths, skins/capes, installed games, saves/player data, mods/modpacks, runtime files and launcher configuration.
- Room account/auth-server/game-path records are exported logically; live SQLite/WAL files are not copied. MMKV uses its backup API rather than copying active mappings.
- Portable Minecraft account records are inside the password-encrypted archive. Expired sessions, revoked tokens or device-bound credentials can require sign-in again. Google backup login does not confer Minecraft ownership.
- Excludes caches, incomplete downloads in caches, older backup ZIPs in `noBackupFilesDir`, staged restores, Android Keystore material and the Google backup session vault. Device-bound publisher credentials are not portable.
- Unreadable sources, unsupported symlinks/special files and overlapping source roots cause export to fail instead of silently reporting a full backup.
- Restored custom game roots are remapped under an app-owned `recovered-games/<restore-id>/` folder, never installed to arbitrary paths supplied by an archive.
- Archive limits: 100 GiB plaintext, 200,000 files; actual capacity depends on free disk. A 512 MiB margin is required. Restore temporarily needs the source ZIP, verified staging, a prepared replacement and preserved original roots; large restores can need several times the backup size. Source data must remain unchanged during export.

## Format and recovery safety

PBKDF2-HMAC-SHA256 (210,000 iterations, random 16-byte salt) derives an AES-256-GCM key. Independently authenticated chunks are at most 1 MiB; entry name, chunk index and length are authenticated. A terminal authenticated chunk prevents silent truncation. The manifest (including paths and SHA-256 checksums) is encrypted. Only the format header, ciphertext lengths and entry count are public.

Restore rejects unsafe paths, unexpected/duplicate entries, oversized content, invalid chunk framing, checksum failures, wrong passwords and insufficient space. No archive extraction writes into live paths. Root replacement uses sibling prepared/old directories and a journal. A process crash before commit rolls back on recovery; after commit it finishes cleanup. Repeated rollback preserves originals already recovered. Executable flags are preserved for runtime binaries. Unsupported overlapping destination layouts are rejected before writes. This is process-crash recovery, not a guarantee against hardware failure, power-loss filesystem corruption or another process modifying shared external storage.

Recovery runs in `:backup_restore`; `ZLApplication` deliberately bypasses settings, account/path managers, native initialization and logging in that process. A normal process started with a pending restore delegates to recovery and exits before opening those consumers. The recovery database remains outside swapped roots and is updated transactionally.

## Hosted backend and remaining setup

Dedicated project: **BLauncher Backups**, ref `sxutcchwypczpznjlxzd` (Singapore).

- Private `launcher-backups` bucket; per-user metadata RLS; authenticated canonical chunk paths.
- 8 MiB storage parts, maximum 10 reservations per user across providers, 256 MiB reserved per user/provider and 768 MiB globally/provider. Reservations round each part up to 8 MiB. Full local ZIPs can be much larger than hosted quotas.
- Quota release is server-side and refuses to release Supabase reservations while stored objects remain. Chunk authorization and release share a database advisory lock. Direct client metadata deletion is revoked. Incomplete Supabase uploads are visible and removable from Backup settings.
- Client keeps a completed local ZIP on quota, network and authorization failures. Publisher Dropbox copies/fallback require explicit opt-in.
- `backup-dropbox` Edge Function is deployed. `verify_jwt=false` is intentional for the new publishable-key configuration: the function itself validates each supplied bearer with Supabase Auth before reading metadata or contacting Dropbox. It never sends Dropbox credentials to Android.
- **Google provider is not yet enabled.** Rotate/revoke the secret previously exposed in chat. Configure a valid Google Web OAuth client ID (complete `.apps.googleusercontent.com` form) and replacement secret in the Supabase dashboard, not in source or chat. Google OAuth authorized redirect: `https://sxutcchwypczpznjlxzd.supabase.co/auth/v1/callback`. Supabase redirect allowlist: `blauncher-backup://oauth/callback`. Test a real sign-in/sign-out/token-refresh after configuration.
- **Publisher Dropbox is not yet authorized.** Create an appropriate Dropbox app and configure `DROPBOX_APP_KEY`, `DROPBOX_APP_SECRET`, `DROPBOX_REFRESH_TOKEN` in Supabase Edge Function secrets via its dashboard/secure deployment environment. The chat connector's authorization is not a deployable token. No owner token is in the APK.
- Player-owned Dropbox currently uses Android export/share, **not a linked Dropbox OAuth/API account**. Automated player-Dropbox synchronization is not implemented.
- Publisher Dropbox reservations deliberately stay reserved after failed-upload cleanup to avoid freeing quota while remote writes may be in flight. Publisher-assisted reconciliation is required to clear those reservations. The app does not offer user deletion of publisher Dropbox reservations.

The first SQL migration documents initial schema creation; the second hardens quota release. The dedicated live project was provisioned in separate SQL calls; do not rerun initial schema creation against it. Backend changes in this branch are confined to this project.

## Validation

Hosted Android CI builds the app, executes the existing policy/security tests plus `BackupArchiveTest` and `BackupDirectoryTransactionTest`, verifies bundled intros/native ABIs/navigation linkage, and checks APK signing. Archive tests cover full content round-trip, concealed names, wrong password, modified/truncated ciphertext, traversal/extra entries, weak passwords, symlinks, excluded live MMKV files and executable flags. Directory tests cover installation, record-commit failure, interrupted install, interrupted cleanup, repeated rollback and overlapping destinations.

`verify_backup_backend.py` performs non-destructive public HTTP checks that anonymous metadata access and anonymous/forged Dropbox authorization are denied. It reports Google enablement but **does not prove an authenticated upload/download or cross-user isolation**.

Before treating backup/restore as production-ready, test on Android 8 and a current physical phone: full game/world/account export and restore; running-game refusal; large/custom/external roots; disk-full at each phase; process termination during each swap/record commit/rollback; executable runtime launch after restore; wrong password/tampered archive; ZArchiver and default picker; Google PKCE/refresh/logout; two-user cloud isolation; both cloud quota paths; interrupted uploads; publisher Dropbox round-trip after authorization. Physical-device recovery and authenticated cloud round-trips have not yet been verified.
