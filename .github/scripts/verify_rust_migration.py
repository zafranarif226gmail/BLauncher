"""Milestone honesty and integration checks; not a full migration certification."""
from pathlib import Path
import tomllib

root = Path('.')
crate = tomllib.loads((root / 'BLauncherCore/rust/Cargo.toml').read_text())
assert crate['lib']['crate-type'] == ['cdylib', 'rlib']
assert ':BLauncherCore' in (root / 'settings.gradle.kts').read_text()
app = root / 'ZalithLauncher/src/main/java/com/movtery/zalithlauncher'
options = (app / 'game/launch/GameFpsOptions.kt').read_text()
assert 'RustLauncherCore.transformFpsOptions(' in options
assert 'RustLauncherCore.readFpsOption(' in options
assert 'atomicWrite(optionsFile, planned)' in options
assert '.blauncher-fps.properties' in options and 'Properties()' in options
assert 'fun set(key:' not in options, 'Old Kotlin domain planner must not remain as a silent fallback'
history = (app / 'game/fps/MeasuredFpsHistory.kt').read_text()
assert 'RustLauncherCore.appendMeasuredFps(' in history
adapter = (root / 'BLauncherCore/src/main/java/com/blauncher/core/RustLauncherCore.java').read_text()
assert 'System.loadLibrary("blauncher_core")' in adapter
assert 'abiVersion() != ABI_VERSION' in adapter
assert 'catch (' not in adapter, 'Do not silently replace missing Rust with a fake implementation'
for component in ('ui/components/IntroVideo.kt', 'ui/components/DeveloperCredit.kt',
                  'ui/screens/content/settings/BackupSettingsScreen.kt', 'utils/network/ConnectivityStatus.kt'):
    assert (app / component).is_file(), component
assert 'stage1' in (root / 'ZalithLauncher/gradle.properties').read_text()
print('Rust stage 1 wired into actual options/history paths; ABI check and existing features preserved.')
