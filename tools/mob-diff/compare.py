"""두 쪽 결과 파일 견주기."""
import collections
import re

LCG_MASK = (1 << 48) - 1
# 서버가 다르게 부르는 목표(이름표는 GoalClasses.exactName 이 바닐라 이름으로 바꾼다)
GOAL_NAMES = {"SitWhenOrderedToDoGoal": "SitWhenOrderedToGoal", "LookAtMobGoal": "LookAtPlayerGoal", "CatNonTameTarget": "NonTameRandomTargetGoal",
              "EatBerriesGoal": "FoxEatBerriesGoal", "ShulkerNearestAttackableTargetGoal": "ShulkerNearestAttackGoal",
              "DefendWanderingTraderGoal": "TraderLlamaDefendWanderingTraderGoal", "TrapGoal": "SkeletonTrapGoal"}


def lines(path):
    return path.read_text().splitlines()


def scenes_of(path):
    out, cur = {}, None
    for line in lines(path):
        if line.startswith("# "):
            cur = out[line[2:]] = []
        else:
            cur.append(line)
    return out


def seed(line):
    m = re.search(r" s(\d+)$| L(\d+) ", line)
    return int(m[1] or m[2]) if m else None


def draws(a, b, limit=3000):
    """난수를 몇 번 뽑으면 a 가 b 가 되는가."""
    if a is None or b is None:
        return "?"
    for i in range(limit):
        if a == b:
            return i
        a = (a * 0x5DEECE66D + 0xB) & LCG_MASK
    return "?"


def kind(line):
    k = line.split(" ")[1]
    return "L" if k[0] == "L" else k


def scenes(work, show):
    a, b = scenes_of(work / "v-sim.txt"), scenes_of(work / "f-sim.txt")
    same, different = [], []
    for name, x in a.items():
        y = b.get(name, [])
        i = next((i for i, (p, q) in enumerate(zip(x, y)) if p != q), min(len(x), len(y)))
        if i == len(x) == len(y):
            same.append(name)
            continue
        v, f = (z[i] if i < len(z) else "END" for z in (x, y))
        different.append(f"{name}@{v.split(' ')[0]}")
        if any(s in name for s in show):
            prev = next((p for p in reversed(x[:i]) if v != "END" and kind(p) == kind(v)), None)
            print(f"{name} {i}/{len(x)}줄")
            if prev:
                print(f"  난수 뽑은 수: 바닐라 {draws(seed(prev), seed(v))}, Furnace {draws(seed(prev), seed(f)) if f != 'END' else '-'}\n  앞    {prev}")
            print(f"  바닐라 {v}\n  Furnace {f}")
    print(f"같음 {len(same)}/{len(a)}")
    if different:
        print("다름 " + " ".join(different))
    return not different


def paths(work, show):
    a, b = lines(work / "v-nav.txt"), lines(work / "f-nav.txt")
    diff = [(x, y) for x, y in zip(a, b) if x != y]
    print(f"같음 {len(a) - len(diff)}/{len(a)}")
    for x, y in diff[:3]:
        print(f"  바닐라 {x}\n  Furnace {y}")
    return not diff and len(a) == len(b)


def mobs(work, show):
    key = lambda line: tuple(line.split(" ")[:2])
    other = {key(line): line for line in lines(work / "f-dump.txt")}

    def parts(line, what):
        if what in ("goals", "targets"):
            line = re.sub(r":(\w+)\[", lambda m: ":" + GOAL_NAMES.get(m[1], m[1]) + "[", line)
            return collections.Counter(re.findall(r"\d+:~?\w+\[[^\]]*\]", line))
        return collections.Counter(re.findall(r"[^\s\[\],]+", line))
    ok = True
    for x in lines(work / "v-dump.txt"):
        k = key(x)
        p, q = parts(x, k[1]), parts(other.get(k, ""), k[1])
        if p != q:
            ok = False
            print(*k, "바닐라에만", list((p - q).elements()), "Furnace 에만", list((q - p).elements()))
    return ok


MODES = {"scenes": scenes, "paths": paths, "mobs": mobs}
