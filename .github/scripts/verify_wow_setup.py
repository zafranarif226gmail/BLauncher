"""Source wiring checks; not a substitute for Android installation/gameplay tests."""
from pathlib import Path
p=Path('ZalithLauncher/src/main/java/com/movtery/zalithlauncher')
home=(p/'ui/screens/content/home/HomeCards.kt').read_text()
assert home.index('DeveloperCredit(modifier') < home.index('WowInstallButton()')
assert 'WowInstallButton' not in (p/'ui/screens/content/LauncherScreen.kt').read_text()
ui=(p/'ui/components/WowInstallButton.kt').read_text()
assert 'Version?' not in ui and 'WowInstaller.install(context)' in ui
setup=(p/'game/download/wow/WowGameSetup.kt').read_text()
for call in ('UnpackJreTask(context, Jre.JRE_17)', 'ForgeVersions.fetchForgeList("1.20.1")',
             'it.versionName == "47.4.2"', 'installer.getTaskPhase(createIsolation = true)',
             'executor.executePhases(', 'check(completed)', 'saveWithThrowable()', 'WowInstanceStore.markReady(directory)',
             'workDirectory = work'):
    assert call in setup, call
assert setup.index('executor.executePhases(') < setup.index('check(completed)') < setup.index('WowInstanceStore.markReady(directory)')
installer=(p/'game/download/wow/WowInstaller.kt').read_text()
assert 'WowSetupSequence.run(' in installer and 'WowGameSetup.install(context, progress)' in installer
assert 'platformCheck = ' in installer and 'WowNativeCompatibility.requireCompatible(' in installer
assert 'physicsRequired = true' in installer and 'wow-android-compatibility.txt' in installer
transaction=(p/'game/download/wow/WowTransaction.kt').read_text()
assert transaction.index('platformCheck(files)') < transaction.index('Files.move(')
assert 'platformCheck(plan.versions.map' in transaction
print('wow is below home credit; awaited game/Forge pipeline, private workspace, native activation gate wired.')
