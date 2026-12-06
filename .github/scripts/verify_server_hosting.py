"""Offline embedded-hosting wiring checks; not a device/provider login test."""
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path('ZalithLauncher/src/main')
app = root / 'java/com/movtery/zalithlauncher'
home = (app / 'ui/screens/content/home/HomeCards.kt').read_text()
card = (app / 'ui/components/ServerHostingCard.kt').read_text()
hosts = (app / 'ui/components/ServerHosts.kt').read_text()
policy = (app / 'ui/components/ServerHostingPolicy.kt').read_text()
launcher = (app / 'ui/screens/content/LauncherScreen.kt').read_text()
main = (app / 'ui/screens/main/MainScreen.kt').read_text()
nav = (app / 'ui/screens/NormalNavKey.kt').read_text()
web = (app / 'ui/screens/content/ServerHostingScreen.kt').read_text()
strings = {row.attrib['name']: row.text for row in ET.parse(root / 'res/values/servers.xml').getroot()}
assert 'listOf(creatorCreditCard(), serverHostingCard())' in home
assert 'SystemCard(id = "system_servers")' in home and 'ServerHostingCard()' in home
assert home.index('DeveloperCredit(modifier') < home.index('WowInstallButton()')
assert 'ServerCardContent(cardId)' in home
assert strings['servers_title'] == 'Servers'
assert 'inside BLauncher' in strings['servers_summary']
assert 'Hosting is provided online' in strings['servers_summary']
assert 'separate' in strings['servers_signin_notice'] and 'client secret' in strings['servers_signin_notice']
for target in ('https://aternos.org/servers/', 'https://www.mcserverhost.com/create-free-server', 'https://www.apect.net'):
    assert target in hosts
assert 'Apect' in strings['servers_summary'] and 'ServerHost.entries.forEach' in card
assert 'LocalUriHandler' not in card and 'openHost?.invoke(host)' in card
assert 'LocalServerHostOpen provides { host -> onOpenServerHost(host.name) }' in launcher
assert 'NormalNavKey.ServerHosting(provider)' in main and 'entry<NormalNavKey.ServerHosting>' in main
assert 'ServerHostingScreen(' in main and 'data class ServerHosting(val provider: String)' in nav
assert 'ServerHost.entries.firstOrNull { it.name == key.provider }' in web
assert 'WebView(context)' in web and 'AndroidView(' in web and 'webView.loadUrl(provider.url)' in web
assert 'visible && online && !loaded' in web and 'webView.stopLoading()' in web
for required in ('settings.allowFileAccess = false', 'settings.allowContentAccess = false',
                 'WebSettings.MIXED_CONTENT_NEVER_ALLOW', 'settings.safeBrowsingEnabled = true',
                 'settings.javaScriptCanOpenWindowsAutomatically = false',
                 'setAcceptThirdPartyCookies(this, false)', 'handler?.cancel()',
                 'ServerHostingPolicy.navigation(provider, url)', 'BackHandler(', 'destroy()',
                 'servers_web_unavailable', 'servers_web_error', 'servers_browser_fallback'):
    assert required in web, required
for forbidden in ('addJavascriptInterface', 'handler?.proceed', 'removeAllCookies', 'deleteQuietly',
                  'evaluateJavascript', 'userAgentString', 'GOCSPX-', 'client_secret', 'ProcessBuilder('):
    assert forbidden not in web + card + hosts + policy, forbidden
assert 'Android does not call shouldOverrideUrlLoading' in web
assert 'ServerHostingPolicy.navigation(provider, url.orEmpty())' in web
assert 'uri.rawUserInfo != null' in policy and 'host.endsWith(".$root")' in policy
assert 'uri.port !in listOf(-1, 443)' in policy
print('Servers opens live in-app WebViews; provider-only HTTPS navigation, safe TLS/file settings, offline handling and explicit external-auth/browser fallback. No OAuth secret, UA spoofing, JS bridge or local-hosting claim.')

# The help paragraph is opt-in only; normal pages have one compact toolbar and a weighted WebView.
help_start = web.index('    if (showHelp) {')
assert 'R.string.servers_signin_notice' not in web[:help_start]
assert 'R.string.servers_signin_notice' in web[help_start:]
assert 'showHelp = true' in web and 'DropdownMenu(expanded = showMenu' in web
assert 'Modifier.fillMaxWidth().weight(1f)' in web
assert 'heightIn(max = 180.dp)' not in web and 'horizontalScroll(' not in web
print('Expanded dashboard: persistent sign-in notice removed; compact toolbar, opt-in help and full remaining viewport.')
