"""Report API authorization without printing credentials, headers or response bodies."""
import json
import os
import urllib.error
import urllib.request
from pathlib import Path

ENDPOINT = 'https://api.curseforge.com/v1/mods/search?gameId=432&pageSize=1'


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        # Never forward an API key to a redirect destination, even another HTTPS host.
        return None


def check_access(key, opener=None):
    key = key.strip()
    if not key:
        return 'missing-key', 'No CurseForge project key is configured. Set the CURSEFORGE_API_KEY Actions secret; do not put its value in chat or source code.'
    if len(key) > 4096 or any(ord(char) < 33 or ord(char) > 126 for char in key):
        return 'invalid-key-format', 'The configured secret has an invalid format. Enter only the key, without extra lines or a variable assignment.'
    try:
        request = urllib.request.Request(ENDPOINT, headers={
            'x-api-key': key, 'Accept': 'application/json', 'User-Agent': 'BLauncher-CI/1.0'})
        client = opener or urllib.request.build_opener(NoRedirect())
        with client.open(request, timeout=30) as response:
            if response.getcode() != 200:
                return 'service-error', 'The official CurseForge endpoint did not return HTTP 200. No credential or response body was printed.'
            body = response.read(1024 * 1024 + 1)
            if len(body) > 1024 * 1024:
                return 'network-or-response-error', 'The API response exceeded the verification limit. No response body was printed.'
            payload = json.loads(body)
            if not isinstance(payload, dict) or not isinstance(payload.get('data'), list):
                return 'network-or-response-error', 'The API response did not match Minecraft search data. No response body was printed.'
        return 'authorized', 'Official Minecraft CurseForge search accepted the configured project credential. This verifies API access, not distribution permission or phone downloads.'
    except urllib.error.HTTPError as error:
        status = 'rejected' if error.code in (401, 403) else 'service-error'
        return status, f'CurseForge search probe returned HTTP {error.code}. Credentials were not printed. Verify project permissions and key validity.'
    except Exception:
        return 'network-or-response-error', 'Could not verify CurseForge API access. No response body or credential was printed.'


def main():
    status, message = check_access(os.environ.get('CURSEFORGE_API_KEY', ''))
    required = os.environ.get('REQUIRE_CURSEFORGE_ACCESS', '').lower() == 'true'
    Path('curseforge-access-report.json').write_text(json.dumps({'status': status, 'message': message}, indent=2) + '\n')
    level = 'notice' if status == 'authorized' else ('error' if required else 'warning')
    print(f'::{level}::{message}')
    summary = os.environ.get('GITHUB_STEP_SUMMARY')
    if summary:
        with open(summary, 'a') as stream:
            stream.write(f'## CurseForge API access\n\n**{status}** — {message}\n')
    # A requested CurseForge-enabled release must fail closed, not publish after a warning.
    return 1 if required and status != 'authorized' else 0


if __name__ == '__main__':
    raise SystemExit(main())
