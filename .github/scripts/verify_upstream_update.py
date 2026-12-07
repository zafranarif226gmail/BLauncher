"""Offline provenance/preservation checks, not a physical-device rendering certification."""
import hashlib
import json
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path('.')
main = root / 'ZalithLauncher/src/main'
app = main / 'java/com/movtery/zalithlauncher'
provenance = json.loads((root / 'third_party/zalith/upstream-2.9.2.json').read_text())
assert provenance['upstream_commit'] == 'ea0a8a64cc2127be605c49117eeb33fbaaf9a49b'
for row in provenance['pristine_key_sources']:
    assert hashlib.sha256((root / row['path']).read_bytes()).hexdigest() == row['sha256'], row['path']
settings = (app / 'setting/BLauncherSettings.kt').read_text()
for key in ('startupIntro', 'providerIntros', 'heavyModpackProfile', 'phoneProtection', 'storageReserveMb',
            'disableVsyncForFps', 'applyFpsLimit', 'gameFpsLimit'):
    assert f'("{key}",' in settings, key
for name in ('GameSettings', 'GameUiSettings', 'ControlSettings', 'RendererSettings', 'LauncherSettings', 'MiscSettings'):
    assert (app / f'setting/{name}.kt').exists()
    assert name + '.reloadAll()' in (app / 'setting/SettingsInitializer.kt').read_text()
assert not (app / 'setting/AllSettings.kt').exists()
application = (app / 'ZLApplication.kt').read_text()
assert application.index('hasPendingRestore(this)') < application.index('MMKV.initialize(this)')
assert application.index('loadAllSettings(this)') < application.index('TaskKeepAlive.initialize(this)')
assert 'DeviceProtection.initialize(this)' in application and 'CurseForgeCredentials.initialize(this)' in application
home = (app / 'ui/screens/content/home/HomeCards.kt').read_text()
assert 'DeveloperCredit(' in home and 'blauncher_unofficial' in home
assert 'Unofficial Modified Version' in (main / 'res/values/branding.xml').read_text()
for path in app.rglob('*.kt'):
    assert 'import com.movtery.zalithlauncher.setting.AllSettings' not in path.read_text(), str(path)
ET.parse(main / 'res/values/strings.xml')
assert 'verifyPinnedUpstreamAssets' in (root / 'ZalithLauncher/build.gradle.kts').read_text()
assert 'implementation(project(":BLauncherCore"))' in (root / 'ZalithLauncher/build.gradle.kts').read_text()
assert 'rootProject.name = "BLauncher"' in (root / 'settings.gradle.kts').read_text()
print('Pinned upstream 2.9.2 rendering/input/startup sources and split settings checked; fork keys, backup restore ordering, branding and Rust integration preserved. Device validation remains outstanding.')
