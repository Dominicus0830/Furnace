#!/usr/bin/env python3
"""새 마크 판을 만드는 가지(ver/<MC>)에서만 쓰는 "아직 실패하는 시험" 목록. 줄어들기만 하는 톱니다.

시험은 하나도 건너뛰지 않고 모두 돈다. 그 결과를 목록과 견준다.
  - 목록에 없는 시험이 실패하면 실패(새로 깨뜨렸다)
  - 목록에 있는 시험이 통과하면 실패(고쳤으면 그 줄을 지운다 — 다시 깨져도 모르는 일이 없게)
  - 시험 JVM 이상 종료·컴파일 오류·시험 0개는 목록과 관계없이 실패
목록이 없는 가지(1.21.1 기준 브랜치)에서는 시험 결과를 그대로 판정으로 쓴다. 목록이 비면 파일을 지운다 — 판을 공개하려면 비어 있어야 한다.

목록: tools/ci/known-failures/<모듈>/<묶음>.txt, 한 줄에 `완전한.클래스#시험 이름`(# 뒤가 `*` 면 그 클래스가 초기화에서 멈춘 것). 묶음마다 제 파일만 고쳐 충돌을 피한다.

  known-failures.py run <모듈> [--results <폴더>] [--log <파일>] -- <명령…>   명령을 돌리고 판정(CI 가 쓴다)
  known-failures.py check <모듈> [--results <폴더>] [--log <파일>]           이미 돌린 결과만 판정
  known-failures.py list <모듈> [--results <폴더>]                            지금 실패하는 시험을 목록 꼴로 찍기
  known-failures.py count                                                      묶음별 남은 수
"""
import argparse
import collections
import glob
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
LISTS = os.path.join(HERE, "known-failures")


def test_name(name):
    """JUnit XML 의 시험 이름에서 실행마다 바뀔 수 있는 꼬리를 뗀다: `hurts(int)[3]` → `hurts`. 이름표(@DisplayName)는 그대로 둔다."""
    return re.sub(r"^(\w+)\(.*$", r"\1", name)


def read_lists(module, lists=LISTS):
    known = {}
    for path in sorted(glob.glob(os.path.join(lists, module, "*.txt"))):
        area = os.path.basename(path)[:-4]
        with open(path, encoding="utf-8") as f:
            for no, line in enumerate(f, 1):
                line = line.rstrip("\n")
                if not line.strip() or line.startswith("//"):
                    continue
                if "#" not in line:
                    sys.exit(f"{path}:{no}: `클래스#시험` 꼴이 아니다: {line}")
                if line in known:
                    sys.exit(f"{path}:{no}: {known[line]}.txt 에도 있는 줄: {line}")
                known[line] = area
    return known


def read_results(folder):
    """(통과, 실패) 열쇠 집합. 같은 이름의 되풀이 시험은 하나라도 실패하면 실패다."""
    passed, failed = set(), set()
    for path in glob.glob(os.path.join(folder, "TEST-*.xml")):
        for case in ET.parse(path).getroot().iter("testcase"):
            cls, name = case.get("classname"), case.get("name")
            key = cls + "#" + ("*" if name in ("initializationError", "executionError") else test_name(name))
            if case.find("failure") is not None or case.find("error") is not None:
                failed.add(key)
            elif case.find("skipped") is None:
                passed.add(key)
    return passed - failed, failed


def crashed(log):
    """시험 실패가 아닌 까닭으로 멈췄으면 그 까닭."""
    if "There were failing tests" not in log:
        return "시험 실패가 아니라 컴파일·환경 오류로 끝났다"
    if "finished with non-zero exit value" in log:
        return "시험 JVM 이 이상 종료했다 — 돌지 않은 시험이 있을 수 있다"
    return None


def judge(known, passed, failed):
    """(목록에 없는 실패, 목록에 있는데 통과한 것). 클래스가 통째로 멈춘 줄(#*)은 그 클래스의 시험이 하나라도 돌면 통과로 본다."""
    ran = {k.split("#")[0] for k in passed | {f for f in failed if not f.endswith("#*")}}
    new = sorted(failed - set(known))
    fixed = sorted(k for k in known if k in passed or (k.endswith("#*") and k not in failed and k.split("#")[0] in ran))
    return new, fixed


def report(module, code, results, log_text, lists=LISTS, out=sys.stdout):
    """판정: 0 통과, 1 실패. 목록이 없으면 명령의 결과 그대로."""
    known = read_lists(module, lists)
    if not known:
        return 1 if code else 0
    if code:
        why = crashed(log_text)
        if why:
            print(f"::error title=알려진 실패로 보지 않음::{module}: {why}", file=out)
            return 1
    passed, failed = read_results(results)
    if not passed and not failed:
        print(f"::error::{module}: 시험 결과가 없다({results})", file=out)
        return 1
    new, fixed = judge(known, passed, failed)
    for t in new:
        print(f"::error title=새로 깨진 시험::{module}: {t}", file=out)
    for t in fixed:
        print(f"::error title=고친 시험 — 목록에서 지울 것::tools/ci/known-failures/{module}/{known[t]}.txt: {t}", file=out)
    still = collections.Counter(known[k] for k in known if k in failed)
    text = f"{module}: 시험 {len(passed) + len(failed)}개 가운데 아직 실패 {sum(still.values())}개" + "".join(f", {a} {n}" for a, n in sorted(still.items()))
    print(f"::warning title=아직 실패하는 시험::{text}", file=out)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
            f.write(text + "\n")
    return 1 if new or fixed else 0


def main(argv):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("mode", choices=["run", "check", "list", "count"])
    ap.add_argument("module", nargs="?")
    ap.add_argument("--results")
    ap.add_argument("--log")
    command = []
    if "--" in argv:
        command = argv[argv.index("--") + 1:]
        argv = argv[:argv.index("--")]
    a = ap.parse_args(argv)
    if a.mode == "count":
        for module in sorted(os.listdir(LISTS)) if os.path.isdir(LISTS) else []:
            for area, n in sorted(collections.Counter(read_lists(module).values()).items()):
                print(f"{module}\t{area}\t{n}")
        return 0
    if not a.module:
        ap.error("모듈 이름이 필요하다")
    results = a.results or os.path.join(REPO, a.module, "build", "test-results", "test")
    if a.mode == "list":
        for t in sorted(read_results(results)[1]):
            print(t)
        return 0
    code, text = 0, ""
    if a.mode == "run":
        if not command:
            ap.error("-- 뒤에 돌릴 명령이 필요하다")
        with open(a.log or os.devnull, "w", encoding="utf-8") as sink:
            p = subprocess.Popen(command, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True, errors="replace")
            keep = []
            for line in p.stdout:
                sys.stdout.write(line)
                sys.stdout.flush()
                sink.write(line)
                if "failing tests" in line or "non-zero exit value" in line:
                    keep.append(line)
            code, text = p.wait(), "".join(keep)
    elif a.log:
        with open(a.log, encoding="utf-8", errors="replace") as f:
            text = f.read()
        code = 0 if "BUILD SUCCESSFUL" in text else 1   # 단계 제한시간으로 끊긴 로그도 실패다
    return report(a.module, code, results, text)


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
