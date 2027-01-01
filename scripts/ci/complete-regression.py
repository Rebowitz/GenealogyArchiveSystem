#!/usr/bin/env python3
"""CI only: decides whether the jobs of one run together are a complete regression.

Each environment runs its tests in two parallel jobs, "product" and "candidate" (Maven profiles product-tests and candidate-tests). Neither is a complete
regression by itself. This fails unless
  - every job the workflow needs ended with success (a skipped or cancelled one did not);
  - every part of every environment delivered its reports, and nothing else did;
  - in each environment, every test of accepted-tests.txt ran exactly once over both parts, and nothing failed or was skipped;
  - in each environment, every test of added-tests.txt ran too, and no test ran that neither file lists;
  - in each environment, every test class in the sources ran;
  - all environments ran the same tests.
A test that is renamed or removed on purpose is changed in accepted-tests.txt in the same commit. A new test is listed in added-tests.txt in the
commit that adds it, so that a new test that runs nowhere is noticed; when the work is accepted, its entries move to accepted-tests.txt.

Usage: complete-regression.py REPORTS ACCEPTED ADDED SOURCES < JSON of the "needs" context
"""
import collections
import glob
import json
import os
import re
import sys
import xml.etree.ElementTree as ET

ENVIRONMENTS = [f"{host}-pg{pg}" for host in ("ubuntu-24.04", "windows-2025") for pg in (16, 18)]
PARTS = ("product", "candidate")
JOBS = ("test",)


def read(folder):
    """How often each test ran, what did not pass, and the classes with reports (ArchUnit names its tests by the simple class name)."""
    ran, bad, classes = collections.Counter(), [], set()
    for kind, sub in (("unit", "surefire-reports"), ("integration", "failsafe-reports")):
        for path in glob.glob(os.path.join(folder, "**", sub, "TEST-*.xml"), recursive=True):
            root = ET.parse(path).getroot()
            cases = list(root.iter("testcase"))
            for case in cases:
                key = f"{kind} {case.get('classname')} {case.get('name')}"
                ran[key] += 1
                if any(case.find(x) is not None for x in ("failure", "error", "skipped")):
                    bad.append(key)
            if cases:
                classes.add(kind + " " + os.path.basename(path)[len("TEST-"):-len(".xml")])
            suites = [root] if root.tag == "testsuite" else root.findall("testsuite")
            if any(int(s.get(x, 0)) for s in suites for x in ("failures", "errors", "skipped")) and not bad:
                bad.append(path)
    return ran, bad, classes


def source_classes(sources):
    """The test classes that Surefire and Failsafe select by name, except abstract ones."""
    out = set()
    for path in glob.glob(os.path.join(sources, "**", "*.java"), recursive=True):
        name = os.path.basename(path)[:-5]
        if not name.endswith(("Test", "IT")):
            continue
        with open(path, encoding="utf-8") as f:
            if re.search(r"\babstract\s+class\s+" + name + r"\b", f.read()):
                continue
        kind = "integration" if name.endswith("IT") else "unit"
        out.add(kind + " " + os.path.relpath(path, sources)[:-5].replace(os.sep, "."))
    return out


def listed(path):
    with open(path, encoding="utf-8") as f:
        lines = [line.rstrip("\n") for line in f if line.strip()]
    return set(lines), sorted(x for x, n in collections.Counter(lines).items() if n > 1)


def check(reports, accepted, added, sources, needs):
    problems, lines = [], []
    for job in JOBS:
        result = needs.get(job, {}).get("result", "missing")
        if result != "success":
            problems.append(f"job '{job}' did not succeed: {result}")
    expected = {f"test-reports-{e}-{p}" for e in ENVIRONMENTS for p in PARTS}
    present = set(os.listdir(reports)) if os.path.isdir(reports) else set()
    problems += [f"no reports: {x}" for x in sorted(expected - present)]
    problems += [f"unexpected reports: {x}" for x in sorted(present - expected)]
    baseline, twice = listed(accepted)
    new, twice_new = listed(added)
    problems += [f"listed more than once: {x}" for x in twice + twice_new + sorted(baseline & new)]
    if not baseline:
        problems.append("the accepted tests are not listed")
    classes = source_classes(sources)
    if not classes:
        problems.append("no test sources found")
    populations = {}
    for e in ENVIRONMENTS:
        total, counts, have = collections.Counter(), [], set()
        for p in PARTS:
            ran, bad, reported = read(os.path.join(reports, f"test-reports-{e}-{p}"))
            have |= reported
            total += ran
            counts.append(f"{p} {sum(ran.values())}")
            if not ran:
                problems.append(f"{e}: no test ran in '{p}'")
            problems += [f"{e}: not passed: {x}" for x in bad]
        problems += [f"{e}: accepted test did not run: {x}" for x in sorted(baseline - set(total))]
        problems += [f"{e}: added test did not run: {x}" for x in sorted(new - set(total))]
        problems += [f"{e}: ran but is not listed: {x}" for x in sorted(set(total) - baseline - new)]
        problems += [f"{e}: ran {n} times: {x}" for x, n in sorted(total.items()) if n > 1]
        problems += [f"{e}: test class did not run: {x}" for x in sorted(classes - have)]
        populations[e] = set(total)
        lines.append(f"{e}: {' + '.join(counts)} = {sum(total.values())} tests; accepted {len(baseline)}, "
                     f"of them run {len(baseline & set(total))}; added {len(new)}, of them run {len(new & set(total))}")
    first = populations[ENVIRONMENTS[0]]
    for e in ENVIRONMENTS[1:]:
        problems += [f"only in one of {ENVIRONMENTS[0]} and {e}: {x}" for x in sorted(first ^ populations[e])]
    lines += [f"added: {x}" for x in sorted(first - baseline)]
    return problems, lines


if __name__ == "__main__":
    found, said = check(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4], json.load(sys.stdin))
    print("\n".join(said))
    for x in found[:200]:
        print("::error title=Incomplete regression::" + x.replace("%", "%25"))
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write("### Complete regression: " + ("NO" if found else "YES") + "\n\n" + "\n".join(f"- {x}" for x in said + found[:200]) + "\n")
    print("COMPLETE REGRESSION" if not found else f"NOT A COMPLETE REGRESSION: {len(found)} problems")
    sys.exit(1 if found else 0)
