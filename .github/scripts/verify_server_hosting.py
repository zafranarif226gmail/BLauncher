"""Offline source wiring checks; not a browser/device or provider-account test."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path('ZalithLauncher/src/main')
app = root / 'java/com/movtery/zalithlauncher'
home = (app / 'ui/screens/content/home/HomeCards.kt').read_text()
ui = (app / 'ui/components/ServerHostingCard.kt').read_text()
hosts = (app / 'ui/components/ServerHosts.kt').read_text()
launcher = (app / 'ui/screens/content/LauncherScreen.kt').read_text()
main = (app / 'ui/screens/main/MainScreen.kt').read_text()
activity = (app / 'ui/activities/MainActivity.kt').read_text()
network = (app / 'utils/network/NetWorkUtils.kt').read_text()
strings = {row.attrib['name']: row.text for row in ET.parse(root / 'res/values/servers.xml').getroot()}
assert 'listOf(creatorCreditCard(), serverHostingCard())' in home
assert 'SystemCard(id = "system_servers")' in home and 'ServerHostingCard()' in home
assert home.index('DeveloperCredit(modifier') < home.index('WowInstallButton()')
assert 'server_card' in home and 'ServerCardContent(cardId)' in home, 'Keep existing join-server cards'
assert strings['servers_title'] == 'Servers'
for key in ('servers_summary', 'servers_open_host', 'servers_offline', 'servers_join_help'):
    assert strings[key] and 'R.string.' + key in ui
assert 'browser' in strings['servers_summary'] and 'not collect' in strings['servers_summary']
assert 'does not automatically' in strings['servers_join_help']
for target in ('https://aternos.org/servers/', 'https://www.mcserverhost.com/create-free-server'):
    assert target in hosts
assert 'ConnectivityStatus.online.collectAsStateWithLifecycle()' in ui
assert 'if (!online)' in ui and 'enabled = online' in ui
assert 'uriHandler.openUri(host.url)' in ui and 'onClick = ' in ui
assert 'LocalUriHandler provides object : UriHandler' in launcher and 'onOpenLink(uri)' in launcher
assert 'EventViewModel.Event.OpenLink(it)' in main
assert 'this@MainActivity.openLink(url)' in activity
assert '.setNegativeButton(R.string.generic_cancel)' in network
assert 'Intent(Intent.ACTION_VIEW, uri)' in network and 'catch (e: Exception)' in network
for forbidden in ('WebView(', 'OkHttpClient(', 'startService(', 'ProcessBuilder(', 'LaunchedEffect(', 'requireInternet('):
    assert forbidden not in ui, forbidden
print('Servers home card: two HTTPS hosts, confirmed external-browser links, offline explanation, no embedded login/local server/automatic requests; existing credit/wow/join cards preserved.')
