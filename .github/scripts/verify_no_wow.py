"""Read-only removal checks; never alters game instances, mods, worlds or runtime data."""
import argparse
from pathlib import Path
import re
import zipfile


def verify_sources(root=Path('.')):
    main = root / 'ZalithLauncher/src/main'
    app = main / 'java/com/movtery/zalithlauncher'
    assert not (app / 'ui/components/WowInstallButton.kt').exists()
    assert not (app / 'game/download/wow').exists()
    for path in main.rglob('*'):
        if path.is_file() and path.suffix in ('.kt', '.java', '.xml'):
            text = path.read_text()
            for marker in ('WowInstallButton', 'WowInstaller', 'game.download.wow', 'R.string.wow_', '<string name="wow_', 'wow!'):
                assert marker not in text, f'Removed setup reference {marker} in {path}'
    home = (app / 'ui/screens/content/home/HomeCards.kt').read_text()
    assert 'listOf(creatorCreditCard())' in home and 'DeveloperCredit(modifier' in home
    launch = (app / 'game/launch/GameLaunchFlow.kt').read_text()
    assert 'runGame(context, version, account)' in launch
    assert 'createGameDownloadTask(' in launch
    assert (app / 'ui/screens/content/VersionsManageScreen.kt').is_file()
    assert (app / 'ui/screens/content/settings/BackupSettingsScreen.kt').is_file()
    workflow = (root / '.github/workflows/apk-fix.yml').read_text()
    assert 'BLAUNCHER_WOW_LIVE' not in workflow and "--tests '*Wow*Test'" not in workflow
    assert 'verify_no_wow.py --apk' in workflow
    print('wow button/setup/presets/resources/busy hooks removed; normal launch/download, versions, credit and Backup remain. No instance/data cleanup added.')


def verify_apk(path):
    # Marker absence only, paired with the existing real APK validity/signature/linkage checks.
    with zipfile.ZipFile(path) as apk:
        dex = [row for row in apk.infolist() if re.fullmatch(r'classes\d*\.dex', row.filename)]
        assert dex, 'APK has no classes DEX'
        for row in dex:
            content = apk.read(row)
            for marker in (b'Lcom/movtery/zalithlauncher/game/download/wow/', b'WowInstallButton'):
                assert marker not in content, f'Removed setup bytecode remains in {row.filename}'
        resources = apk.read('resources.arsc')
        for name in ('wow_title', 'wow_install', 'wow_close', 'wow_description', 'wow_warning',
                     'wow_create_choice', 'wow_physics_choice', 'wow_create_description'):
            assert name.encode() not in resources and name.encode('utf-16-le') not in resources, 'Removed setup resource remains'
    print('Packaged APK: no removed setup class markers or resource names. No game/native execution performed.')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apk', type=Path)
    args = parser.parse_args()
    verify_sources()
    if args.apk:
        verify_apk(args.apk)


if __name__ == '__main__':
    main()
