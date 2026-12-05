"""Save the audit's compressed JSON annotations through GitHub's API, not native binaries.
Requires configured gh authentication; never asks for or reads credentials itself.
"""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import re
import subprocess
import zlib

REPOSITORY = "zafranarif226gmail/BLauncher"


def decode_evidence(annotations):
    parts, total = {}, None
    for row in annotations:
        match = re.fullmatch(r"VS audit evidence (\d+) of (\d+)", row.get("title", ""))
        if not match:
            continue
        index, expected = map(int, match.groups())
        if not 1 <= expected <= 40 or (total is not None and expected != total) or index in parts:
            raise ValueError("Inconsistent audit annotation sequence")
        total = expected
        parts[index] = row["message"]
    if not total or set(parts) != set(range(1, total + 1)):
        raise ValueError("Incomplete audit evidence; use the full workflow artifact")
    encoded = "".join(parts[index] for index in range(1, total + 1))
    if len(encoded) > 140000:
        raise ValueError("Audit annotation payload too large")
    compressed = base64.b64decode(encoded, validate=True)
    inflater = zlib.decompressobj()
    raw = inflater.decompress(compressed, 4 * 1024 * 1024 + 1)
    if len(raw) > 4 * 1024 * 1024 or not inflater.eof or inflater.unused_data:
        raise ValueError("Invalid/oversized compressed audit report")
    data = json.loads(raw)
    if data.get("android_release_ready") is not False or data.get("android_native_built") is not False:
        raise ValueError("This collector only accepts evidence-only, blocked reports")
    return raw, data


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--job", type=int, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.job <= 0 or args.output.suffix != ".json" or args.output.exists():
        parser.error("Use a positive job ID and a NEW .json output path; no files/APKs are overwritten")
    def api(path, paginate=False):
        command = ["gh", "api", f"repos/{REPOSITORY}/" + path]
        if paginate:
            command.append("--paginate")
        return json.loads(subprocess.check_output(command))
    raw, data = decode_evidence(api(f"check-runs/{args.job}/annotations?per_page=100", paginate=True))
    job = api(f"actions/jobs/{args.job}")
    target = json.loads((Path(__file__).resolve().parents[2] / "third_party/valkyrien-android/audit-target.json").read_text())
    if data["source_audit"]["commit"] != target["source_commit"] or job["conclusion"] != "success":
        raise ValueError("Wrong source or unsuccessful evidence job")
    saved = {"provenance": {"repository": REPOSITORY, "job": args.job, "run": job["run_id"], "url": job["html_url"],
                            "driver_commit": job.get("head_sha"), "raw_report_sha256": hashlib.sha256(raw).hexdigest(),
                            "scope": "Successful AUDIT job, NOT an Android build or release."}, "audit": data}
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x") as file:
        json.dump(saved, file, indent=2)
        file.write("\n")
    print(f"Saved {args.output}: {data['status']}; no Android native build or release.")


if __name__ == "__main__":
    main()
