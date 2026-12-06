"""Regression check for removal of the added hosting UI, not deletion of user/server data."""
from pathlib import Path

root = Path('ZalithLauncher/src/main')
app = root / 'java/com/movtery/zalithlauncher'
removed = [
    'ui/components/ServerHostingCard.kt',
    'ui/components/ServerHosts.kt',
    'ui/components/ServerHostingPolicy.kt',
    'ui/screens/content/ServerHostingScreen.kt',
]
for name in removed:
    assert not (app / name).exists(), name
assert not (root / 'res/values/servers.xml').exists()
for path in root.rglob('*'):
    if path.is_file() and path.suffix in ('.kt', '.java', '.xml'):
        text = path.read_text()
        for marker in ('ServerHosting', 'LocalServerHostOpen', 'onOpenServerHost', 'system_servers',
                       'aternos.org', 'mcserverhost.com', 'apect.net'):
            assert marker not in text, f'Removed hosting reference {marker} in {path}'
home = (app / 'ui/screens/content/home/HomeCards.kt').read_text()
assert 'fun systemCards(): List<SystemCard> = listOf(creatorCreditCard())' in home
assert home.index('DeveloperCredit(modifier') < home.index('WowInstallButton()')
assert 'ServerCardContent(cardId)' in home and 'listOf(versionCardType, serverCardType)' in home
main = (app / 'ui/screens/main/MainScreen.kt').read_text()
assert 'entry<NormalNavKey.Multiplayer>' in main and 'EventViewModel.Event.Launch.PlayServer(target, address)' in main
assert 'entry<NormalNavKey.WebScreen>' in main, 'Preserve unrelated web pages'
for name in ('ServerCardContent.kt', 'ServerCardManager.kt', 'ServerCardModels.kt'):
    assert (app / 'ui/screens/content/home/server' / name).is_file()
assert (app / 'ui/screens/content/MultiplayerScreen.kt').is_file()
workflow = Path('.github/workflows/apk-fix.yml').read_text()
assert "--tests '*ServerHostsTest'" not in workflow and "--tests '*ServerHostingPolicyTest'" not in workflow
print('Added hosting section/providers/WebView route/resources removed; original multiplayer, saved join-card wiring, generic web pages, creator credit and wow! preserved. No user-data migration/deletion added.')
