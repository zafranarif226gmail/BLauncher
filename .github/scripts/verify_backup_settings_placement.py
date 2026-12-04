"""Source-level layout/navigation regression check; not a physical UI test."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path('ZalithLauncher/src/main')
source = root / 'java/com/movtery/zalithlauncher/ui/screens/content'
other = (source / 'settings/OtherSettingsScreen.kt').read_text()
settings = (source / 'SettingsScreen.kt').read_text()
backup = (source / 'settings/BackupSettingsScreen.kt').read_text()
credit_end = other.index('DeveloperCredit()') + len('DeveloperCredit()')
card_start = other.index('SettingsCard(', credit_end)
assert not other[credit_end:card_start].strip(), 'Backup card must immediately follow the credit'
card_end = other.index('Text(stringResource(R.string.fps_title)', card_start)
card = other[card_start:card_end]
assert 'title = stringResource(R.string.settings_backup)' in card
assert 'key.backStack.navigateTo(NormalNavKey.Settings.Backup)' in card, 'Push the Backup route so Back preserves Other'
assert 'CategoryItem(NormalNavKey.Settings.Backup,' not in settings, 'Do not retain the top-level Backup tab'
assert 'entry<NormalNavKey.Settings.Backup>' in settings, 'Keep existing Backup route/data functionality'
assert 'if (settingsScreenKey == NormalNavKey.Settings.Backup) NormalNavKey.Settings.Other' in settings
assert 'key.backStack.removeLastOrNull()' in backup and 'key.backStack.navigateOnce(NormalNavKey.Settings.Other)' in backup
resources = {e.attrib['name']: e.text for e in ET.parse(root / 'res/values/other_settings.xml').getroot()}
assert resources['settings_backup_summary'] and resources['settings_backup_back']
print('Backup placement verified: Settings → Other → creator credit → Backup; route and return navigation preserved.')
