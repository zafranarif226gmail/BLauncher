"""Public/non-destructive checks only; no fake login or private backup fixtures."""
import json
import urllib.request
import urllib.error
from pathlib import Path
URL = 'https://sxutcchwypczpznjlxzd.supabase.co'
KEY = 'sb_publishable_w9AMvqsNjZIK2a2KnxfiIQ_C60U0-qg'

def get(path, auth=None):
    headers = {'apikey': KEY}
    if auth:
        headers['Authorization'] = auth
    request = urllib.request.Request(URL+path, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=30) as result:
            return result.status, result.read(16384)
    except urllib.error.HTTPError as error:
        return error.code, error.read(16384)

status, body = get('/auth/v1/settings')
assert status == 200, f'Auth service unavailable: {status}'
google_enabled = bool(json.loads(body).get('external', {}).get('google'))
status, _ = get('/rest/v1/launcher_backups?select=id&limit=1')
assert status in (401, 403), f'Anonymous metadata access must be denied: {status}'
metadata_status = status
status, _ = get('/functions/v1/backup-dropbox?action=status')
assert status == 401, f'Anonymous publisher Dropbox gateway access must be denied: {status}'
status, _ = get('/functions/v1/backup-dropbox?action=status', 'Bearer invalid')
assert status == 401, f'Forged publisher Dropbox authentication must be denied: {status}'
report = {'anonymousMetadataDenied': True, 'anonymousMetadataHttp': metadata_status,
          'anonymousAndForgedDropboxAuthDenied': True, 'googleEnabled': google_enabled,
          'authenticatedRoundTripTested': False}
Path('backup-backend-report.json').write_text(json.dumps(report, indent=2)+'\n')
print('::notice::Live backup backend denied anonymous metadata access and anonymous/forged Dropbox authentication.')
if not google_enabled:
    print('::warning::Google provider is not configured. A rotated Google secret and complete client ID must be configured server-side before live sign-in can work. Local ZIP backup remains available.')
