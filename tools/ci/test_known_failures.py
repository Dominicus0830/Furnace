#!/usr/bin/env python3
"""known-failures.py 의 규칙 시험(몇 초, 바닐라 jar·gradle 없이)."""
import importlib.util
import io
import os
import tempfile
import unittest

spec = importlib.util.spec_from_file_location("known_failures", os.path.join(os.path.dirname(os.path.abspath(__file__)), "known-failures.py"))
kf = importlib.util.module_from_spec(spec)
spec.loader.exec_module(kf)

FAILED = "There were failing tests. See the report"


class KnownFailures(unittest.TestCase):
    def setUp(self):
        self.dir = tempfile.TemporaryDirectory()
        self.lists = os.path.join(self.dir.name, "lists")
        self.results = os.path.join(self.dir.name, "results")
        os.makedirs(os.path.join(self.lists, "m"))
        os.makedirs(self.results)

    def tearDown(self):
        self.dir.cleanup()

    def known(self, area, *lines):
        with open(os.path.join(self.lists, "m", area + ".txt"), "w", encoding="utf-8") as f:
            f.write("// 설명\n" + "\n".join(lines) + "\n")

    def ran(self, **cases):
        """클래스 a.T 의 시험: 이름=통과 여부."""
        body = "".join(f'<testcase name="{n}" classname="a.T">{"" if ok else "<failure/>"}</testcase>' for n, ok in cases.items())
        with open(os.path.join(self.results, "TEST-a.T.xml"), "w", encoding="utf-8") as f:
            f.write(f"<testsuite>{body}</testsuite>")

    def verdict(self, code, log=FAILED):
        self.out = io.StringIO()
        return kf.report("m", code, self.results, log, self.lists, self.out)

    def test_without_a_list_the_result_is_the_verdict(self):
        self.assertEqual(0, self.verdict(0))
        self.assertEqual(1, self.verdict(1))

    def test_listed_failures_pass_and_are_counted(self):
        self.known("entity", "a.T#x")
        self.ran(x=False, y=True)
        self.assertEqual(0, self.verdict(1))
        self.assertIn("entity 1", self.out.getvalue())

    def test_a_new_failure_fails(self):
        self.known("entity", "a.T#x")
        self.ran(x=False, y=False)
        self.assertEqual(1, self.verdict(1))
        self.assertIn("a.T#y", self.out.getvalue())

    def test_a_fixed_test_must_leave_the_list(self):
        self.known("entity", "a.T#x")
        self.ran(x=True)
        self.assertEqual(1, self.verdict(0))
        self.assertIn("entity.txt: a.T#x", self.out.getvalue())

    def test_a_listed_test_outside_this_shard_is_ignored(self):
        self.known("entity", "a.T#x", "b.Other#z")
        self.ran(x=False)
        self.assertEqual(0, self.verdict(1))

    def test_crashes_compile_errors_and_empty_runs_always_fail(self):
        self.known("entity", "a.T#x")
        self.ran(x=False)
        self.assertEqual(1, self.verdict(1, "Compilation failed"))
        self.assertEqual(1, self.verdict(1, FAILED + "\nfinished with non-zero exit value 134"))
        os.remove(os.path.join(self.results, "TEST-a.T.xml"))
        self.assertEqual(1, self.verdict(0))

    def test_a_class_that_stops_in_its_setup(self):
        self.known("entity", "a.T#*")
        self.ran(initializationError=False)
        self.assertEqual(0, self.verdict(1))
        self.ran(x=True)
        self.assertEqual(1, self.verdict(0))
        self.ran(x=False)
        self.assertEqual(1, self.verdict(1))

    def test_repeated_and_parameterised_names_are_one_test(self):
        self.assertEqual("hurts", kf.test_name("hurts(int)[3]"))
        self.assertEqual("hurts", kf.test_name("hurts()"))
        self.assertEqual("이름표 (설명)", kf.test_name("이름표 (설명)"))


if __name__ == "__main__":
    unittest.main()
