#!/usr/bin/env python3
"""몹 장면 대조: 같은 씨앗으로 바닐라 서버와 Furnace 의 몹을 한 틱씩 돌려 값을 견준다. 쓰는 법은 README.md."""
import argparse
import os
import pathlib
import re
import shutil
import subprocess
import sys

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent
OPENS = ["--add-opens", "java.base/java.lang=ALL-UNNAMED", "--add-opens", "java.base/java.util=ALL-UNNAMED"]

# 장면마다 같은 차례로 만든 객체가 같은 씨앗을 받게 한다(바닐라 RandomSupport, Furnace RandomSeeds 에 끼워 넣는다)
FIXED_SEED = """
    static final java.util.Map<String, Integer> CNT = new java.util.HashMap<>();
    public static void resetSeeds() {
        CNT.clear();
        try {
            var f = Class.forName("java.lang.Math$RandomNumberGeneratorHolder").getDeclaredField("randomNumberGenerator");
            f.setAccessible(true);
            ((java.util.Random) f.get(null)).setSeed(99);
        } catch (ReflectiveOperationException e) { throw new RuntimeException(e); }
    }
    static synchronized long fixedSeed() {
        String who = "?";
        for (StackTraceElement e : new Throwable().getStackTrace()) {
            String c = e.getClassName();
            if (c.contains("RandomSupport") || c.contains("RandomSe") || c.contains("RandomSource")) continue;
            if (!e.getMethodName().equals("<init>")) break;
            who = c.substring(c.lastIndexOf('.') + 1).toLowerCase();
        }
        return who.hashCode() * 0x9E3779B97F4A7C15L + CNT.merge(who, 1, Integer::sum) * 7919L;
    }
"""
SEED_PAIR = """public record Seed128bit(long seedLo, long seedHi) {
      public Seed128bit xor(long a, long b) { return new Seed128bit(seedLo ^ a, seedHi ^ b); }
      public Seed128bit xor(Seed128bit o) { return xor(o.seedLo, o.seedHi); }
      public Seed128bit mixed() { return new Seed128bit(mixStafford13(seedLo), mixStafford13(seedHi)); }
   }
}
"""


def replace_once(text, old, new, what):
    if text.count(old) != 1:
        sys.exit(f"{what}: 고칠 자리를 못 찾음: {old}")
    return text.replace(old, new)


def compile_java(sources, out, classpath):
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir(parents=True)
    r = subprocess.run(["javac", "-proc:none", "-nowarn", "-d", str(out), "-cp", classpath, *map(str, sources)], capture_output=True, text=True)
    if r.returncode:
        sys.exit("컴파일 실패\n" + "\n".join(r.stderr.splitlines()[:40]))


class Tool:
    def __init__(self, version, work):
        self.work = work
        self.cache = pathlib.Path.home() / ".cache/furnace-vanilla-extract" / version
        if not (self.cache / "work/server-mojmap.jar").exists():
            sys.exit(f"바닐라 {version} 이 없다. 먼저 python3 tools/mcup/mcup.py prepare {version}")
        self.env = dict(os.environ, MOB_DIFF_OUT=str(work), MOB_DIFF_DATA=str(work / "data"))
        work.mkdir(parents=True, exist_ok=True)
        if not (work / "data").exists():
            (work / "data").mkdir()
            (work / "data/data").symlink_to(self.cache / "decompiled/data")

    def generated(self, name, text, package=None):
        """바닐라·서버 소스에서 만든 파일은 작업 폴더에만 둔다(저장소에 넣지 않는다)."""
        p = self.work / "gen" / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text((f"package {package};\n" if package else "") + text)
        return p

    def vanilla(self, main, *args):
        jars = [self.cache / "work/server-mojmap.jar", *sorted((self.cache / "work/libs").rglob("*.jar"))]
        cp = ":".join(map(str, jars))
        s = (self.cache / "decompiled/net/minecraft/world/level/levelgen/RandomSupport.java").read_text()
        s = s.replace("import com.google.common.annotations.VisibleForTesting;\n", "").replace("   @VisibleForTesting\n", "")
        s = re.sub(r"return SEED_UNIQUIFIER\.updateAndGet\(.*?System\.nanoTime\(\);", "return fixedSeed();", s, count=1, flags=re.S)
        s = s[:s.index("public record Seed128bit")] + SEED_PAIR
        s = replace_once(s, "public final class RandomSupport {", "public final class RandomSupport {" + FIXED_SEED, "RandomSupport")
        out = self.work / "vanilla-classes"
        compile_java([*(HERE / "common").glob("*.java"), *(HERE / "vanilla").glob("*.java"), self.generated("vanilla/RandomSupport.java", s)], out, cp)
        run = self.work / "run"
        shutil.rmtree(run / "world", ignore_errors=True)
        run.mkdir(exist_ok=True)
        (run / "eula.txt").write_text("eula=true\n")
        (run / "server.properties").write_text("level-type=minecraft\\:flat\nlevel-seed=1\ngenerate-structures=false\nspawn-animals=false\nspawn-monsters=false\n"
                                               "spawn-npcs=false\nview-distance=4\nsimulation-distance=4\nonline-mode=false\ndifficulty=normal\nserver-port=25599\n")
        self.java(main, [str(out), cp], args, run, self.work / "vanilla.log", [])

    def furnace(self, main, *args):
        cp = self.furnace_classpath()
        src = ROOT / "furnace-server/src/main/java/org/domi/furnace/server/block/RandomSeeds.java"
        s = replace_once(src.read_text(), "return SEEDED ? derive(ownerKey, purpose) : uniqueSeed();", "return fixedSeed();", "RandomSeeds")
        s = re.sub(r"(public final class RandomSeeds \{)", lambda m: m[1] + FIXED_SEED, s, count=1)
        gen = [self.generated("furnace/RandomSeeds.java", s)]
        gen += [self.generated("furnace/" + p.name, p.read_text(), "org.domi.furnace.server.entity") for p in (HERE / "common").glob("*.java")]
        out = self.work / "furnace-classes"
        compile_java([*(HERE / "furnace").glob("*.java"), *gen], out, cp)
        self.java(main, [str(out), cp], args, self.work, self.work / "furnace.log", ["-ea"])

    def furnace_classpath(self):
        """시험 실행 경로(서버 클래스·리소스·라이브러리)를 gradle 에게 물어 온다. 서버도 이때 컴파일된다."""
        script = self.generated("classpath.gradle", """allprojects { afterEvaluate { if (path == ':furnace-server') tasks.register('mobDiffClasspath') {
    def cp = sourceSets.main.runtimeClasspath
    dependsOn cp
    doLast { println 'CLASSPATH=' + cp.asPath }
} } }
""")
        cmd = ["./gradlew", "-q", "-I", str(script), *os.environ.get("MOB_DIFF_GRADLE", "").split(), "-PskipOracle=true", ":furnace-server:mobDiffClasspath"]
        r = subprocess.run(cmd, cwd=ROOT, capture_output=True, text=True)
        m = re.search(r"^CLASSPATH=(.*)$", r.stdout, re.M)
        if not m:
            sys.exit("서버 컴파일 실패\n" + "\n".join((r.stdout + r.stderr).splitlines()[-40:]))
        return m[1]

    def java(self, main, cp, args, cwd, log, flags):
        with open(log, "w") as f:
            r = subprocess.run(["java", *OPENS, "-Xmx3G", *flags, "-cp", ":".join(cp), main, *args], cwd=cwd, env=self.env, stdout=f, stderr=subprocess.STDOUT)
        if r.returncode:
            sys.exit(f"{main} 이 {r.returncode} 로 끝남. 기록: {log}")


MODES = {"scenes": ("Sim", "org.domi.furnace.server.entity.FSim"), "paths": ("Nav", "org.domi.furnace.server.entity.ai.FNav"),
         "mobs": ("Dump", "org.domi.furnace.server.entity.FDump")}


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("mode", choices=MODES)
    ap.add_argument("arg", nargs="?", help="scenes: solo·night·water·pair 또는 이름/지형/틱/시각,… · paths: 땅 개수(기본 40)")
    ap.add_argument("--version", default="1.20.1")
    ap.add_argument("--work", type=pathlib.Path, default=pathlib.Path("/tmp/mob-diff"))
    ap.add_argument("--furnace-only", action="store_true", help="바닐라 결과는 앞선 것을 다시 쓴다")
    ap.add_argument("--show", nargs="*", default=[], help="이 글자가 이름에 든 장면의 첫 차이를 보인다")
    a = ap.parse_args()
    import compare
    tool = Tool(a.version, a.work.resolve())
    vanilla, furnace = MODES[a.mode]
    args = {"scenes": [a.arg or "solo"], "paths": [a.arg or "40"], "mobs": []}[a.mode]
    if not a.furnace_only:
        tool.vanilla(vanilla, *args)
    tool.furnace(furnace, *args)
    sys.exit(0 if compare.MODES[a.mode](tool.work, a.show) else 1)


if __name__ == "__main__":
    main()
