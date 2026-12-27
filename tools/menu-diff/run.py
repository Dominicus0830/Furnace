#!/usr/bin/env python3
"""창 클릭 대조: 같은 무작위 클릭열을 바닐라와 Furnace 의 창에 넣고 칸·커서·던진 것을 한 단계씩 견준다. 쓰는 법은 README.md."""
import argparse
import collections
import importlib.util
import itertools
import os
import pathlib
import shutil
import sys

HERE = pathlib.Path(__file__).resolve().parent
spec = importlib.util.spec_from_file_location("mob_diff_run", HERE.parent / "mob-diff/run.py")
mob = importlib.util.module_from_spec(spec)
spec.loader.exec_module(mob)


class Tool(mob.Tool):
    def generated(self, name, text, package=None):
        """Furnace 쪽은 시험용 플레이어·서버를 쓰므로 시험 실행 경로로 컴파일한다."""
        return super().generated(name, text.replace("sourceSets.main.runtimeClasspath", "sourceSets.test.runtimeClasspath"), package)

    def vanilla(self, *args):
        cp = ":".join(map(str, [self.cache / "work/server-mojmap.jar", *sorted((self.cache / "work/libs").rglob("*.jar"))]))
        out = self.work / "vanilla-classes"
        nullable = super().generated("vanilla/Nullable.java", "public @interface Nullable {}\n", "javax.annotation")   # 서버 jar 에 없는 표시
        mob.compile_java([nullable, *(HERE / "common").glob("*.java"), *(HERE / "vanilla").glob("*.java"), HERE.parent / "mob-diff/vanilla/Boot.java"], out, cp)
        run = self.work / "run"
        shutil.rmtree(run / "world", ignore_errors=True)
        run.mkdir(exist_ok=True)
        (run / "eula.txt").write_text("eula=true\n")
        (run / "server.properties").write_text("level-type=minecraft\\:flat\nlevel-seed=1\ngenerate-structures=false\nspawn-animals=false\nspawn-monsters=false\n"
                                               "spawn-npcs=false\nview-distance=2\nsimulation-distance=2\nonline-mode=false\nserver-port=25598\nmax-tick-time=-1\n")
        self.java("VMenu", [str(out), cp], args, run, self.work / "vanilla.log", [])

    def furnace(self, *args):
        cp = self.furnace_classpath()
        gen = [self.generated("furnace/" + p.name, p.read_text(), "org.domi.furnace.server.menu") for p in (HERE / "common").glob("*.java")]
        out = self.work / "furnace-classes"
        mob.compile_java([*(HERE / "furnace").glob("*.java"), *gen], out, cp)
        self.java("org.domi.furnace.server.menu.FMenu", [str(out), cp], args, mob.ROOT / "furnace-server", self.work / "furnace.log", ["-ea"])


def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("menus", nargs="?", default="all")
    ap.add_argument("--cases", type=int, default=200)
    ap.add_argument("--steps", type=int, default=60)
    ap.add_argument("--seed", type=int, default=1)
    ap.add_argument("--show", type=int, default=2, help="창마다 보일 차이 수")
    ap.add_argument("--version", default="1.20.1")
    ap.add_argument("--work", type=pathlib.Path, default=pathlib.Path("/tmp/menu-diff"))
    ap.add_argument("--furnace-only", action="store_true")
    a = ap.parse_args()
    tool = Tool(a.version, a.work.resolve())
    v, f = tool.work / "vanilla.txt", tool.work / "furnace.txt"
    args = [a.menus, str(a.seed), str(a.cases), str(a.steps)]
    if not a.furnace_only:
        tool.vanilla(str(v), *args)
    tool.furnace(str(f), *args)
    sys.exit(compare(v, f, a.show))


def show_diff(before, p, q):
    """달라진 칸만: 앞 단계 → 바닐라 / Furnace."""
    head, b, x, y = p.split(" ", 3)[:3], *(line.rstrip("\n").split(" ") for line in (before, p, q))
    print(*head)
    for name, a, other in (("  앞     ", b, (x, y)), ("  바닐라 ", x, (y,)), ("  Furnace", y, (x,))):
        left = list(a[3:])
        for o in other[:1]:
            for t in o[3:]:
                if t in left:
                    left.remove(t)
        print(name, *left)


def cases(path):
    """장면 하나씩 (이름, 줄들)."""
    with open(path) as lines:
        for name, group in itertools.groupby(lines, lambda line: line.split(" ", 1)[0]):
            yield name, list(group)


def compare(v, f, show):
    """장면마다 첫 차이만 센다(그 뒤는 앞 차이가 번진 것)."""
    total, bad, thrown = collections.Counter(), collections.Counter(), collections.Counter()
    for (name, x), (_, y) in zip(cases(v), cases(f), strict=True):
        menu = name.split("/")[0]
        total[menu] += 1
        for i, (p, q) in enumerate(itertools.zip_longest(x, y, fillvalue="- - -\n")):
            if p.split(" ", 2)[2].startswith("!"):   # 바닐라가 예외를 낸 자리: 견줄 정답이 없다
                thrown[menu] += 1
                break
            if p != q:
                bad[menu] += 1
                if bad[menu] <= show:
                    show_diff(x[max(0, i - 1)], p, q)
                break
    for m, n in total.items():
        print(f"{m}: {n}판 중 다름 {bad[m]}" + (f", 바닐라가 예외 {thrown[m]}" if thrown[m] else ""))
    return 1 if bad else 0


if __name__ == "__main__":
    main()
