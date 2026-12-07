"""Source regression check: remove only Google login, keep independent local features."""
from pathlib import Path
import xml.etree.ElementTree as ET

main = Path('ZalithLauncher/src/main')
java = main / 'java/com/movtery/zalithlauncher'
manifest = (main / 'AndroidManifest.xml').read_text()
assert 'BackupAuthActivity' not in manifest
assert 'blauncher-backup' not in manifest
assert 'BackupRestoreActivity' in manifest
for path in java.rglob('*.kt'):
    text = path.read_text()
    for removed in ('StartupGoogleSignIn', 'BackupAuthFeedback', 'BackupOAuth', 'StartupSignInPolicy', 'BackupCloud.signIn(', 'BackupCloud.completeSignIn('):
        assert removed not in text, f'Google sign-in reference left in {path}: {removed}'
startup = (java / 'ui/components/IntroVideo.kt').read_text()
assert 'fun StartupIntro()' in startup and 'IntroVideo("blauncher.mp4")' in startup
assert 'BLauncherSettings.startupIntro.getValue()' in startup
assert 'StartupIntro()' in (java / 'ui/activities/MainActivity.kt').read_text()
backup = (java / 'ui/screens/content/settings/BackupSettingsScreen.kt').read_text()
for feature in ('BackupManager.create(', 'BackupManager.stageRestore(', 'Download backup (.zip)', 'Download from backup (.zip)', 'Save to my Dropbox / share ZIP', 'BackupCloud.download(', 'BackupCloud.upload('):
    assert feature in backup, f'Unrelated backup feature removed: {feature}'
cloud = (java / 'backup/BackupCloud.kt').read_text()
for removed in ('/auth/v1/authorize', 'grant_type=pkce', 'code_verifier', 'suspend fun signIn('):
    assert removed not in cloud
for keep in ('grant_type=refresh_token', 'suspend fun download(', 'suspend fun upload('):
    assert keep in cloud
assert (java / 'utils/network/ConnectivityStatus.kt').exists()
assert (java / 'ui/components/OfflineStatusBanner.kt').exists()
assert (java / 'ui/components/DeveloperCredit.kt').exists()
ET.parse(main / 'AndroidManifest.xml')
resources = ET.parse(main / 'res/values/other_settings.xml').getroot()
assert not any(e.attrib.get('name', '').startswith(('startup_google_', 'backup_google_')) for e in resources)
print('Google login removed. Startup intro, local ZIP/restore/Dropbox export, existing cloud transfers, offline mode and credit retained.')
