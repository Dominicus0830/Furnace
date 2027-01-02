#!/usr/bin/env python3
"""판을 올릴 때 월드젠 정답 파일(furnace-server/src/test/resources/worldgen/fixtures/<판>)을 지금 판의 바닐라로 다시 뽑는다.

무엇을 뽑을지는 이미 있는 파일 이름이 정한다(`featurespill_51532_1_0.bin` → 씨앗 51532, 인자 `featurespill:1:0`).
Paper 개발 번들을 받을 수 있는 곳에서 된다(못 받으면 --classpath·--agent). 뽑은 뒤 `git status` 로 달라진 파일을 본다.

  python3 worldgen-oracle/regen.py [--jobs 3] [--only surface,carver] [--gradle "-I <init 스크립트>"]
"""
import argparse
import collections
import concurrent.futures
import os
import re
import shlex
import struct
import subprocess
import sys
import tempfile

REPO = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PLAIN = {"feature_order.txt": "featureorder", "structure_order.txt": "structorder", "biome_info_noise.bin": "biomeinfonoise"}
NOISE = {"noise_improved": "improved:", "noise_normal": "normal:", "noise_blended": "blended:", "legacy_normal": "legacynormal:"}
CHUNK = {"chunk": "", **{k: k + ":" for k in ("surface", "aquifer", "carver", "biome", "featurefull", "featurespill", "featurestruct", "structplacement")}}


def argument(name, folder):
    """정답 파일 이름 → (종류, 씨앗, OracleMain 인자)."""
    if name in PLAIN:
        return PLAIN[name], "0", PLAIN[name]
    kind, seed, rest = re.fullmatch(r"([a-z_]+?)_(-?\d+)((?:_-?\d+)*)\.\w+", name).groups()
    if kind == "rng":
        with open(os.path.join(folder, name), "rb") as f:
            return kind, seed, f"rng:{struct.unpack('<i', f.read(4))[0]}"
    if kind in NOISE:
        return kind, "0", NOISE[kind] + seed
    return kind, seed, CHUNK[kind] + rest[1:].replace("_", ":")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("--jobs", type=int, default=3)
    p.add_argument("--batch", type=int, default=25, help="JVM 하나가 맡는 파일 수")
    p.add_argument("--only", help="종류 이름, 쉼표로")
    p.add_argument("--classpath", help="개발 번들을 못 받는 곳에서 쓸 클래스 경로(이미 컴파일한 정답기:서버 jar:라이브러리). --agent 와 함께")
    p.add_argument("--agent", help="VanillaDoubles 에이전트 jar")
    p.add_argument("--gradle", default="", help="gradlew 에 더 줄 인자")
    o = p.parse_args()
    with open(os.path.join(REPO, "gradle/minecraft.properties"), encoding="utf-8") as f:
        tag = re.search(r"^mc\.resourceTag=(.+)$", f.read(), re.M)[1].strip()
    folder = os.path.join(REPO, "furnace-server/src/test/resources/worldgen/fixtures", tag)
    work = collections.defaultdict(list)
    for name in sorted(os.listdir(folder)):
        kind, seed, arg = argument(name, folder)
        if not o.only or kind in o.only.split(","):
            work[seed].append(arg)
    if o.classpath:
        classpath, agent = o.classpath, os.path.abspath(o.agent)
    else:
        out = subprocess.run(["./gradlew", "-q", *shlex.split(o.gradle), ":worldgen-oracle:classes", ":worldgen-oracle:printClasspath"],
                             cwd=REPO, check=True, stdout=subprocess.PIPE, text=True).stdout
        classpath = re.search(r"^CLASSPATH=(.+)$", out, re.M)[1]
        agent = re.search(r"^AGENT=(.+)$", out, re.M)[1]
    batches = [(seed, args[i:i + o.batch]) for seed, args in work.items() for i in range(0, len(args), o.batch)]

    def run(batch):
        seed, args = batch
        with tempfile.TemporaryDirectory() as here:                      # JVM 마다 제 폴더: 바닐라 로거가 logs/latest.log 를 다투지 않게
            os.symlink(os.path.join(REPO, "furnace-server"), os.path.join(here, "furnace-server"))
            done = subprocess.run(["java", "-Xmx2G", f"-javaagent:{agent}", f"-Doracle.resourceTag={tag}", "-cp", classpath, "org.domi.oracle.OracleMain", seed, *args],
                                  cwd=here, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        wrote = done.stdout.count("Wrote ")
        print(f"씨앗 {seed}: {len(args)}개 중 {wrote}개 씀" + ("" if done.returncode == 0 else "\n" + done.stdout[-3000:]), flush=True)
        return done.returncode == 0 and wrote >= len(args)

    with concurrent.futures.ThreadPoolExecutor(o.jobs) as pool:
        ok = all(list(pool.map(run, batches)))
    print("모두 뽑음" if ok else "못 뽑은 것이 있다")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main())
