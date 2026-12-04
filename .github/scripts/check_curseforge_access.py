"""Only reports status, never credentials, request headers or response bodies."""
import json
import os
import urllib.error
import urllib.request
from pathlib import Path

key = os.environ.get('CURSEFORGE_API_KEY', '').strip()
if not key:
    status = 'missing-key'
    message = 'This build has no CurseForge API key. Official CurseForge search is unavailable; the app offers an explicit Modrinth alternative. Configure the CURSEFORGE_API_KEY repository secret with an authorized project key to enable official access.'
else:
    request = urllib.request.Request(
        'https://api.curseforge.com/v1/mods/search?gameId=432&pageSize=1',
        headers={'x-api-key': key, 'Accept': 'application/json', 'User-Agent': 'BLauncher-CI/1.0'})
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            payload = json.load(response)
            assert isinstance(payload.get('data'), list)
        status = 'authorized'
        message = 'Official CurseForge search accepted the configured project credential.'
    except urllib.error.HTTPError as error:
        status = 'rejected' if error.code in (401, 403) else 'service-error'
        message = f'CurseForge search probe returned HTTP {error.code}. Credentials were not printed. Check project permissions and key validity.'
    except Exception:
        status = 'network-or-response-error'
        message = 'Could not verify CurseForge API access. No response body or credential was printed.'
Path('curseforge-access-report.json').write_text(json.dumps({'status': status, 'message': message}, indent=2) + '\n')
print(('::notice::' if status == 'authorized' else '::warning::') + message)
summary = os.environ.get('GITHUB_STEP_SUMMARY')
if summary:
    with open(summary, 'a') as stream:
        stream.write(f'## CurseForge API access\n\n**{status}** — {message}\n')
