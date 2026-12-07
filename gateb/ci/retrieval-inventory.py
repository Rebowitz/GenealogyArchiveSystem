#!/usr/bin/env python3
"""TEST-ONLY (D4-40 §24). Builds a retrieval inventory of hosted Gate B workflow artifacts from the GitHub API, in the
column layout of RETRIEVAL-INVENTORY-D4-39.csv, so the owner can preserve the original artifact ZIPs without
reconstructing anything from terminal output. A run that produced no artifact gets an explicit NO-ZIP status row.

Usage: retrieval-inventory.py <owner/repo> <output.csv> <request>=<run_id>[:<note>] ...
Requires the GitHub CLI (`gh`) to be authenticated. Reads only; downloads nothing."""
import csv
import json
import subprocess
import sys

GH = r"C:\Program Files\GitHub CLI\gh.exe" if sys.platform.startswith("win") else "gh"


def api(path):
    out = subprocess.run([GH, "api", path], check=True, stdout=subprocess.PIPE, universal_newlines=True, encoding="utf-8").stdout
    return json.loads(out)


def main():
    repo, target = sys.argv[1], sys.argv[2]
    rows = []
    for spec in sys.argv[3:]:
        request, rest = spec.split("=", 1)
        run_id, _, note = rest.partition(":")
        run = api(f"repos/{repo}/actions/runs/{run_id}")
        arts = api(f"repos/{repo}/actions/runs/{run_id}/artifacts?per_page=100").get("artifacts", [])
        label = "HARNESS SHAKEDOWN — NOT GATE B EVIDENCE"
        if not arts:
            rows.append([request, run_id, run["head_sha"], "(none)", "", "", "", run["created_at"], "", "",
                         "NO-ZIP: no artifact (" + (note or f"run conclusion {run.get('conclusion')}") + ")"])
            continue
        for a in sorted(arts, key=lambda x: x["name"]):
            digest = (a.get("digest") or "")
            digest = digest[7:] if digest.startswith("sha256:") else digest
            cls = label if a["name"].startswith("gateb-shakedown-") else (
                "helper (AU-6 legacy artifacts; same run)" if a["name"] == "gateb-legacy-artifacts" else label)
            if note:
                cls = cls + "; " + note
            rows.append([request, run_id, run["head_sha"], a["name"], a["id"], a["size_in_bytes"], digest,
                         a["created_at"], a["expires_at"], a["expired"], cls])
    with open(target, "w", newline="", encoding="utf-8") as f:
        w = csv.writer(f, lineterminator="\n")
        w.writerow(["request", "run_id", "head_sha", "artifact", "artifact_id", "bytes", "github_sha256", "created_at",
                    "expires_at", "expired", "classification"])
        w.writerows(rows)
    print(f"{len(rows)} rows -> {target}")


if __name__ == "__main__":
    main()
