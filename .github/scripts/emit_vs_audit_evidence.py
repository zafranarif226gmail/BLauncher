"""Expose small compressed report chunks through check annotations, never native binaries.
The ordinary artifact remains the primary complete raw tool-output bundle.
"""
import argparse
import base64
import json
from pathlib import Path
import zlib


def chunks(data):
    # Validate that we are forwarding the report format, not arbitrary files/binaries.
    report = json.loads(data)
    if report.get("android_release_ready") is not False or report.get("android_native_built") is not False:
        raise ValueError("Only blocked, evidence-only reports may be forwarded by this tool")
    encoded = base64.b64encode(zlib.compress(data, level=9)).decode("ascii")
    parts = [encoded[index:index + 3500] for index in range(0, len(encoded), 3500)]
    if len(parts) > 40:
        raise ValueError("Report too large for check annotations; use the workflow artifact")
    return parts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--report", type=Path, required=True)
    parser.add_argument("--batch", type=int, choices=range(4), required=True)
    args = parser.parse_args()
    if not args.report.is_file():
        raise SystemExit("Audit report unavailable")
    parts = chunks(args.report.read_bytes())
    # Actions keeps at most ten notices per step. Separate batches retain all chunks.
    for index in range(args.batch * 10, min((args.batch + 1) * 10, len(parts))):
        print(f"::notice title=VS audit evidence {index + 1:02d} of {len(parts):02d}::{parts[index]}")


if __name__ == "__main__":
    main()
