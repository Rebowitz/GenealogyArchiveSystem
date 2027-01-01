#!/usr/bin/env python3
"""Runs the real gate over small invented runs: one that is complete, and each way in which one may not be."""
import importlib.util
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("complete-regression.py").resolve()
spec = importlib.util.spec_from_file_location("gate", str(SCRIPT))
gate = importlib.util.module_from_spec(spec)
spec.loader.exec_module(gate)
OK = {"test": {"result": "success"}}


def suite(cls, *cases):
    body = "".join(f'<testcase classname="{cls}" name="{n}">{x}</testcase>' for n, x in cases)
    return f'<testsuite name="{cls}" tests="{len(cases)}" failures="0" errors="0" skipped="0">{body}</testsuite>'


class CompleteRegressionTest(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp())
        self.addCleanup(shutil.rmtree, str(self.dir))
        for e in gate.ENVIRONMENTS:
            self.put(e, "product", "surefire-reports", "p.ATest", ("a", ""))
            self.put(e, "product", "surefire-reports", "p.ArchTest", ("rule", ""), simple_name=True)
            self.put(e, "product", "failsafe-reports", "p.BIT", ("b(int)[1]", ""), ("b(int)[2]", ""))
            self.put(e, "candidate", "failsafe-reports", "p.CIT", ("c", ""), ("new", ""))
        (self.dir / "accepted.txt").write_text("unit p.ATest a\nintegration p.BIT b(int)[1]\nintegration p.BIT b(int)[2]\nintegration p.CIT c\n")
        (self.dir / "added.txt").write_text("integration p.CIT new\nunit ArchTest rule\n")
        src = self.dir / "src" / "p"
        src.mkdir(parents=True)
        for n in ("ATest", "ArchTest", "BIT", "CIT", "Helper"):
            (src / (n + ".java")).write_text(f"package p;\nclass {n} {{ }}\n")
        (src / "BaseIT.java").write_text("package p;\npublic abstract class BaseIT { }\n")

    def put(self, env, part, sub, cls, *cases, simple_name=False):
        folder = self.dir / "reports" / f"test-reports-{env}-{part}" / "target" / sub
        folder.mkdir(parents=True, exist_ok=True)
        (folder / f"TEST-{cls}.xml").write_text(suite(cls.split(".")[-1] if simple_name else cls, *cases))

    def run_gate(self, needs=OK):
        env = dict(os.environ)
        env.pop("GITHUB_STEP_SUMMARY", None)
        r = subprocess.run([sys.executable, str(SCRIPT), "reports", "accepted.txt", "added.txt", "src"], input=json.dumps(needs), cwd=str(self.dir),
                           env=env, stdout=subprocess.PIPE, stderr=subprocess.PIPE, universal_newlines=True)
        return r.returncode, r.stdout + r.stderr

    def refused(self, what, needs=OK):
        code, said = self.run_gate(needs)
        self.assertEqual(code, 1, said)
        self.assertIn(what, said)

    def test_complete(self):
        code, said = self.run_gate()
        self.assertEqual(code, 0, said)
        self.assertIn("added: integration p.CIT new", said)

    def test_a_job_that_did_not_succeed(self):
        for result in ("failure", "cancelled", "skipped"):
            self.refused("job 'test' did not succeed: " + result, {"test": {"result": result}})
        self.refused("job 'test' did not succeed: missing", {"candidate": {"result": "success"}})

    def test_a_part_without_reports(self):
        shutil.rmtree(str(self.dir / "reports" / "test-reports-windows-2025-pg18-candidate"))
        self.refused("no reports: test-reports-windows-2025-pg18-candidate")

    def test_an_accepted_test_that_did_not_run(self):
        self.put("windows-2025-pg16", "product", "failsafe-reports", "p.BIT", ("b(int)[1]", ""))
        self.refused("windows-2025-pg16: accepted test did not run: integration p.BIT b(int)[2]")

    def test_an_accepted_test_missing_everywhere(self):
        for e in gate.ENVIRONMENTS:
            self.put(e, "product", "failsafe-reports", "p.BIT", ("b(int)[1]", ""))
        self.refused("accepted test did not run: integration p.BIT b(int)[2]")

    def test_an_added_test_missing_everywhere(self):
        for e in gate.ENVIRONMENTS:
            self.put(e, "candidate", "failsafe-reports", "p.CIT", ("c", ""))
        self.refused("ubuntu-24.04-pg16: added test did not run: integration p.CIT new")

    def test_a_new_test_that_is_not_listed(self):
        (self.dir / "added.txt").write_text("unit ArchTest rule\n")
        self.refused("windows-2025-pg18: ran but is not listed: integration p.CIT new")

    def test_a_test_listed_twice(self):
        (self.dir / "added.txt").write_text("integration p.CIT new\nintegration p.CIT c\nunit ArchTest rule\n")
        self.refused("listed more than once: integration p.CIT c")

    def test_a_class_that_neither_part_selects(self):
        (self.dir / "src" / "p" / "DIT.java").write_text("package p;\nclass DIT { }\n")
        self.refused("test class did not run: integration p.DIT")

    def test_a_test_that_did_not_pass(self):
        for x in ("<skipped/>", "<failure/>", "<error/>"):
            self.put("ubuntu-24.04-pg16", "candidate", "failsafe-reports", "p.CIT", ("c", x), ("new", ""))
            self.refused("ubuntu-24.04-pg16: not passed: integration p.CIT c")

    def test_a_test_in_both_parts(self):
        for e in gate.ENVIRONMENTS:
            self.put(e, "candidate", "failsafe-reports", "p.BIT", ("b(int)[1]", ""))
        self.refused("ran 2 times: integration p.BIT b(int)[1]")

    def test_environments_that_differ(self):
        self.put("ubuntu-24.04-pg18", "candidate", "failsafe-reports", "p.CIT", ("c", ""))
        self.refused("integration p.CIT new")


if __name__ == "__main__":
    unittest.main()
