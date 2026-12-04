#!/usr/bin/env python3
"""TEST-ONLY (D4-39 CW-9, GB-IR-09). Writes UPLOAD-MANIFEST.tsv into a shakedown upload directory before it is
uploaded, accounting for EVERY file that will be in the artifact (exact, case-sensitive relative paths), so internal
completeness can be checked independently of the outer ZIP digest.

Usage: upload-manifest.py <upload-dir> <cell> <job-status>

Header lines (#): label, request, workflow run id and attempt, head commit, cell, job status, payload status.
payload status: CASE-OUTPUT (at least one case result file), or NO-PAYLOAD with the reason class derived from the job
status (failure/cancelled/skipped before any case ran). Each row: sha256, bytes, class (case-evidence | helper-document
| per-run-manifest), path. The manifest itself is the only file not listed (it cannot contain its own digest).
"""
import hashlib
import os
import sys

HELPERS = {'RUNS.md', 'ARTIFACTS.md', 'legacy-artifacts.txt', 'ARCHIVE-INVENTORY.csv'}


def main():
    root, cell, status = sys.argv[1], sys.argv[2], sys.argv[3]
    os.makedirs(root, exist_ok=True)
    rows = []
    case_output = False
    for d, _, files in os.walk(root):
        for f in files:
            p = os.path.join(d, f)
            rel = os.path.relpath(p, root).replace(os.sep, '/')
            if rel == 'UPLOAD-MANIFEST.tsv':
                continue
            b = open(p, 'rb').read()
            if f in HELPERS:
                cls = 'helper-document'
            elif f.startswith('MANIFEST') or f.endswith('.sha256'):
                cls = 'per-run-manifest'
            else:
                cls = 'case-evidence'
                if f in ('SHAKEDOWN-OBSERVATIONS.txt', 'events.jsonl', 'results.jsonl'):
                    case_output = True
            rows.append((hashlib.sha256(b).hexdigest(), len(b), cls, rel))
    rows.sort(key=lambda r: r[3])
    payload = 'CASE-OUTPUT' if case_output else 'NO-PAYLOAD (job status %s: no case result was produced in this cell)' % status
    env = os.environ
    with open(os.path.join(root, 'UPLOAD-MANIFEST.tsv'), 'w', encoding='utf-8', newline='\n') as out:
        out.write('# HARNESS SHAKEDOWN — NOT GATE B EVIDENCE\n')
        out.write('# request=%s run=%s attempt=%s commit=%s cell=%s job_status=%s\n' % (
            env.get('GAS_GATEB_SHAKEDOWN', ''), env.get('GITHUB_RUN_ID', ''), env.get('GITHUB_RUN_ATTEMPT', ''),
            env.get('GITHUB_SHA', ''), cell, status))
        out.write('# payload=%s files=%d\n' % (payload, len(rows)))
        out.write('# sha256\tbytes\tclass\tpath\n')
        for r in rows:
            out.write('%s\t%d\t%s\t%s\n' % r)
    print('UPLOAD-MANIFEST: %d files, payload %s' % (len(rows), payload))


if __name__ == '__main__':
    main()
