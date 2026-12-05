"""Read public Valdroid project metadata only. Never download or execute a port binary."""
import hashlib
import json
from pathlib import Path
import re
import urllib.error
import urllib.parse
import urllib.request


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


def read_public(url):
    parsed = urllib.parse.urlsplit(url)
    if parsed.scheme != "https" or parsed.hostname not in {"api.modrinth.com", "www.curseforge.com"} or parsed.username or parsed.port:
        raise ValueError("Unapproved metadata origin")
    request = urllib.request.Request(url, headers={"User-Agent": "BLauncher-feasibility-audit/1.0 (public metadata only)"})
    try:
        with urllib.request.build_opener(NoRedirect).open(request, timeout=45) as response:
            raw = response.read(3 * 1024 * 1024 + 1)
            if len(raw) > 3 * 1024 * 1024:
                raise ValueError("Public metadata response too large")
            return {"url": url, "http": response.status, "bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest()}, raw
    except urllib.error.HTTPError as error:
        return {"url": url, "http": error.code}, None
    except (urllib.error.URLError, TimeoutError, OSError) as error:
        return {"url": url, "error_type": type(error).__name__}, None


def main():
    result = {"scope": "Untrusted public project metadata only; no binary/source correctness, licence grant or Android compatibility certified.", "binary_downloaded": False, "executed": False, "probes": []}
    for url in ["https://api.modrinth.com/v2/search?query=valdroid&limit=10", "https://api.modrinth.com/v2/project/valdroid", "https://www.curseforge.com/minecraft/mc-mods/valdroid"]:
        row, raw = read_public(url)
        if raw:
            text = raw.decode("utf-8", errors="replace")
            if urllib.parse.urlsplit(url).hostname == "api.modrinth.com":
                row["public_metadata"] = json.loads(text)
            else:
                # Record public source links, not arbitrary page instructions or executable content.
                normalized = text.replace("\\/", "/").replace("\\u002F", "/")
                row["github_links"] = sorted(set(re.findall(r'https://github\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+', normalized)))
                row["title"] = re.findall(r"<title>(.*?)</title>", text, re.S)[:1]
                row["metadata_snippets"] = [normalized[max(0, m.start()-80):m.end()+220] for m in list(re.finditer(r'(?i)sourceUrl|source_code|licenseName|projectId|arm64|krunch|physx|glibc|bionic', normalized))[:25]]
        result["probes"].append(row)
        message = json.dumps(row).replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        print(f"::notice title=VS public port lead::{message[:14000]}")
    output = Path("vs-port-leads")
    output.mkdir(exist_ok=False)
    (output / "public-metadata.json").write_text(json.dumps(result, indent=2) + "\n")


if __name__ == "__main__":
    main()
