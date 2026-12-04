#!/usr/bin/env python3
"""TEST-ONLY (D4-39 CW-9, GB-IR-09). READ-ONLY external keyed inventory of a preserved shakedown archive.

Usage: archive-inventory.py <archive-root> <preservation-csv> <output-csv>

The archive's original ZIP files are opened read-only and never modified, re-packed or re-downloaded. One row per
(request, artifact) from the owner's preservation CSV, plus one row per ZIP member for members NOT covered by an inner
manifest (exact, case-sensitive ZIP member names), plus explicit rows for runs/cells that have no ZIP. Columns:

  key, request, run, artifact, artifact_id, outer_sha256, outer_status, row_kind, member, member_bytes,
  member_sha256, coverage, classification, note

classification of an artifact row:
  CASE-EVIDENCE-WITH-MANIFEST  inner manifest(s) present; listed members verified (case-sensitive) against them
  HELPER-ONLY-NO-PAYLOAD       only helper documents (RUNS.md, ARTIFACTS.md, legacy-artifacts.txt); no case output
  LEGACY-ARTIFACTS             the AU-6 legacy JAR transport artifact
  NO-ZIP                       no artifact exists for this run/cell (cancelled, skipped, failed before upload)
Outer ZIP integrity (the digest GitHub served) is reported separately from inner evidence completeness.
"""
import csv
import hashlib
import io
import os
import sys
import zipfile

HELPERS = {'RUNS.md', 'ARTIFACTS.md', 'legacy-artifacts.txt'}

# Independently identified absences (review of 2026-12-03, §10), keyed by request; kept verbatim as facts.
ABSENT = [
    ('sd-20261201-01', '46791959764', 'gateb-shakedown-L16', 'no ZIP: no successful cell upload for L16 (independent review §10)'),
    ('sd-20261202-05', '46806546204', '(all)', 'guarded run cancelled; zero jobs and zero artifacts at inspection (independent review §10)'),
    ('sd-20261203-12', '47068610566', '(all)', 'empty artifact list: Ubuntu preparation and legacy build failed, both matrices skipped (independent review §10)'),
]


def sha(b):
    return hashlib.sha256(b).hexdigest()


def manifests(z):
    """Inner manifests: '<sha256>  <relative path>' lines in files named MANIFEST*, *.sha256 or SHA256SUMS."""
    out = {}
    for n in z.namelist():
        base = n.rsplit('/', 1)[-1]
        if base.startswith('MANIFEST') or base.endswith('.sha256') or base == 'SHA256SUMS':
            d = n.rsplit('/', 1)[0] + '/' if '/' in n else ''
            for line in z.read(n).decode('utf-8', 'replace').splitlines():
                parts = line.strip().split(None, 1)
                if len(parts) == 2 and len(parts[0]) == 64:
                    rel = parts[1].lstrip('*')
                    out[d + rel] = (parts[0].lower(), n)
    return out


def main():
    root, pres, outp = sys.argv[1], sys.argv[2], sys.argv[3]
    rows = []
    with open(pres, encoding='utf-8-sig', newline='') as f:
        records = list(csv.DictReader(f))
    for rec in records:
        req, run, art = rec['Request'], rec['Run'], rec['Artifact']
        path = os.path.join(root, req, art + '.zip')
        key = '%s/%s/%s' % (req, run, art)
        if not os.path.isfile(path):
            rows.append([key, req, run, art, rec['ArtifactId'], '', rec['Status'], 'artifact', '', '', '', '', 'NO-ZIP',
                         'listed in the preservation CSV but no ZIP at ' + path])
            continue
        data = open(path, 'rb').read()
        outer = sha(data)
        outer_ok = outer == rec['ExpectedSHA256'].lower()
        z = zipfile.ZipFile(io.BytesIO(data))
        names = z.namelist()
        lower = {}
        collisions = []
        for n in names:
            if n.lower() in lower:
                collisions.append(n)
            lower[n.lower()] = n
        man = manifests(z)
        verified = mismatched = missing = 0
        for rel, (digest, src) in man.items():
            if rel not in names:
                missing += 1
                continue
            if sha(z.read(rel)) == digest:
                verified += 1
            else:
                mismatched += 1
        manifest_files = {n for n in names if n.rsplit('/', 1)[-1].startswith('MANIFEST') or n.endswith('.sha256') or n.endswith('SHA256SUMS')}
        uncovered = [n for n in names if not n.endswith('/') and n not in man and n not in manifest_files]
        base_names = {n.rsplit('/', 1)[-1] for n in names if not n.endswith('/')}
        if art == 'gateb-legacy-artifacts':
            cls = 'LEGACY-ARTIFACTS'
        elif base_names <= HELPERS:
            cls = 'HELPER-ONLY-NO-PAYLOAD'
        elif man:
            cls = 'CASE-EVIDENCE-WITH-MANIFEST'
        else:
            cls = 'CASE-EVIDENCE-NO-MANIFEST'
        note = 'outer sha256 %s; %d manifest entries verified, %d mismatched, %d listed but absent; %d members outside any manifest' % (
            'matches the preservation record' if outer_ok else 'DIFFERS from the preservation record', verified, mismatched, missing,
            len(uncovered))
        if collisions:
            note += '; case-insensitive name collisions: ' + ', '.join(collisions)
        rows.append([key, req, run, art, rec['ArtifactId'], outer, rec['Status'], 'artifact', '', str(len(data)), '',
                     'manifest' if man else 'none', cls, note])
        for n in uncovered:
            b = z.read(n)
            base = n.rsplit('/', 1)[-1]
            rows.append([key + '!' + n, req, run, art, rec['ArtifactId'], '', '', 'member-outside-manifest', n, str(len(b)), sha(b),
                         'not in an inner manifest (covered by the outer ZIP digest only)',
                         'HELPER-DOCUMENT' if base in HELPERS else 'EVIDENCE-OUTSIDE-MANIFEST', ''])
    for req, run, art, why in ABSENT:
        rows.append(['%s/%s/%s' % (req, run, art), req, run, art, '', '', '', 'absent', '', '', '', '', 'NO-ZIP', why])
    with open(outp, 'w', encoding='utf-8', newline='') as f:
        w = csv.writer(f, lineterminator='\n')
        w.writerow(['key', 'request', 'run', 'artifact', 'artifact_id', 'outer_sha256', 'outer_status', 'row_kind', 'member',
                    'member_bytes', 'member_sha256', 'coverage', 'classification', 'note'])
        w.writerows(rows)
    print('%d rows written to %s' % (len(rows), outp))


if __name__ == '__main__':
    main()
