#!/usr/bin/env python3
"""두 작업 나무(바꾸기 전 A, 바꾼 뒤 B)에서 같은 벤치를 A B B A 차례로 새 JVM 에서 돌려 견준다.

    python3 tools/bench/ab.py <A 나무> <B 나무> --bench ManyPlayersTickBench --rounds 3 -D furnace.bench.players=300,500

A 와 B 에 같은 나무를 주면 흔들림(A 대 A)만 잰다. 벤치 JSON(build/bench/<벤치>*.json)의 숫자 칸마다 실행별 값의 중앙값과 B/A 를 찍는다.
판정은 하지 않는다: '흔들림' 은 A 실행끼리의 최대-최소를 중앙값으로 나눈 것이고, B/A 의 차이가 그보다 작으면 이 자료로는 말할 수 없다.
"""
import argparse
import json
import pathlib
import statistics
import subprocess
import sys

DEFAULT_KEYS = ("cpuTick_p50_ms", "cpuTick_p95_ms", "phasePlayer_p50_ms", "phaseVisibility_p50_ms", "allocBytesPerTick_p50")


def run(tree, bench, props, gradle_args):
    out = tree / "furnace-server" / "build" / "bench"
    for old in out.glob(bench + "*.json"):
        old.unlink()
    cmd = ["./gradlew", *gradle_args, "-PskipOracle=true", ":furnace-server:bench", "--tests", f"*{bench}*", *(f"-D{p}" for p in props)]
    r = subprocess.run(cmd, cwd=tree, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
    if r.returncode != 0:
        sys.exit(f"벤치 실패({tree}):\n" + r.stdout[-4000:])
    found = {f.stem: json.loads(f.read_text(encoding="utf-8")) for f in sorted(out.glob(bench + "*.json"))}
    if not found:
        sys.exit(f"벤치 결과가 없다: {out}/{bench}*.json")
    return found


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("a", type=pathlib.Path)
    ap.add_argument("b", type=pathlib.Path)
    ap.add_argument("--bench", required=True)
    ap.add_argument("--rounds", type=int, default=3, help="A B B A 한 바퀴가 실행 넷(기본 3)")
    ap.add_argument("--keys", default=",".join(DEFAULT_KEYS))
    ap.add_argument("-D", dest="props", action="append", default=[], metavar="키=값", help="벤치 JVM 속성")
    ap.add_argument("--gradle-arg", action="append", default=[])
    ap.add_argument("--json", type=pathlib.Path, help="실행별 값을 모두 적을 파일")
    o = ap.parse_args()
    trees = {"A": o.a.resolve(), "B": o.b.resolve()}
    runs = {"A": [], "B": []}
    for n in range(o.rounds):
        for side in "ABBA":
            print(f"[{n + 1}/{o.rounds}] {side}", file=sys.stderr, flush=True)
            runs[side].append(run(trees[side], o.bench, o.props, o.gradle_arg))
    if o.json:
        o.json.write_text(json.dumps(runs, ensure_ascii=False, indent=1), encoding="utf-8")
    for name in runs["A"][0]:
        print(f"\n{name} (A {len(runs['A'])}번, B {len(runs['B'])}번)")
        print(f"{'칸':<26}{'A 중앙값':>14}{'B 중앙값':>14}{'B/A':>9}{'흔들림':>9}")
        for key in o.keys.split(","):
            a = [r[name][key] for r in runs["A"] if r.get(name, {}).get(key) is not None]
            b = [r[name][key] for r in runs["B"] if r.get(name, {}).get(key) is not None]
            if not a or not b:
                continue
            ma, mb = statistics.median(a), statistics.median(b)
            if not ma:
                continue
            print(f"{key:<28}{ma:>14.3f}{mb:>14.3f}{mb / ma:>10.3f}{(max(a) - min(a)) / ma:>10.1%}")


if __name__ == "__main__":
    main()
