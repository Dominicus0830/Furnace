#!/usr/bin/env python3
"""빠진 Bukkit API 추상 멤버마다 Paper Craft 구현 몸통을 찾아 클래스별 카드(.md)로 만든다.

사용: api-cards.py --gap gap.tsv --api paper-api.jar --server paper-server-mojmap.jar
                   --compat <컴파일된 compat 클래스 폴더> --out <카드 폴더> [--src furnace-compat-paper/src]
  - gap.tsv 는 tools/compat/api-gap.py 의 출력(CLASS|MEMBER ...). MEMBER 중 '추상' 멤버만 카드로 만든다
    (인터페이스의 비 default·비 static 메서드, 추상 클래스의 abstract 메서드).
  - Paper 서버 jar 의 org.bukkit.craftbukkit.* 중 그 API 형을 구현하는 클래스에서 같은 이름·서술자의 몸통을 javap -c 로 뽑는다.
  - 몸통이 부르는 net/minecraft 메서드가 Furnace shim(compat 클래스)에서 없는지(없음)·던지기만 하는지(던짐)·구현됐는지(구현) 표시한다.
  - 분류(휴리스틱): 넘기기만 함 = NMS 호출 1개 이하의 짧은 몸통, 틀로 됨 = 변환 도우미만 쓰는 중간 몸통
    (분기 3개 이하·NMS 호출 3개 이하), 손으로 = 나머지. 몸통 못 찾음은 별도 목록.
  - 출력: <out>/<패키지 경로>/<클래스>.md, <out>/SUMMARY.md, <out>/not-found.tsv. 입력만 읽는다(저장소 build 밖에 쓸 것).
"""
import argparse
import os
import re
import subprocess
from collections import defaultdict

HDR = re.compile(r"^(?:public |protected |private )?(?:abstract |final |static |sealed |non-sealed )*"
                 r"(class|interface|enum|@interface|record) ([\w.$]+)(.*)\{$")
MEM = re.compile(r"^  ((?:public |protected |private |static |final |abstract |default |native |synchronized |"
                 r"transient |volatile )*)(?:<[^>]*>\s*)?[\w.$\[\]<>?, &]+? ([\w$]+)\(.*\);$")
CTOR = re.compile(r"^  ((?:public |protected |private )?)[\w.$]+\(.*\);$")


def run(cmd):
    return subprocess.run(cmd, capture_output=True, text=True, errors="replace").stdout


def jar_classes(jar, prefix):
    import zipfile
    with zipfile.ZipFile(jar) as z:
        return [n[:-6].replace("/", ".") for n in z.namelist()
                if n.endswith(".class") and n.replace("/", ".").startswith(prefix)]


def parse_sigs(cp, names, flags):
    """{클래스: (헤더, [(수식어, 이름, 서술자)])}"""
    out = {}
    for i in range(0, len(names), 300):
        cur = None
        pend = None
        for line in run(["javap"] + flags + ["-cp", cp] + names[i:i + 300]).splitlines():
            m = HDR.match(line) if not line.startswith(" ") else None
            if m:
                cur = m.group(2)
                out[cur] = (m.group(3), [])
                continue
            if cur is None:
                continue
            mm = MEM.match(line)
            if mm:
                pend = (mm.group(1), mm.group(2))
                continue
            if CTOR.match(line) and "(" in line and not MEM.match(line):
                pend = ("", "<init>")
                continue
            d = re.match(r"^\s+descriptor: (.*)$", line)
            if d and pend:
                out[cur][1].append((pend[0], pend[1], d.group(1)))
            pend = None if d else pend
    return out


def supers(header):
    h = re.sub(r"<[^<>]*>", "", re.sub(r"<[^<>]*>", "", header))
    res = []
    for kw in ("extends", "implements"):
        m = re.search(kw + r"\s+([\w.$, ]+?)(?=\s+implements|\s+permits|\s*$)", h)
        if m:
            res += [s.strip() for s in m.group(1).split(",") if s.strip()]
    return res


def bodies(cp, cls):
    """javap -c -p 로 {(이름, 서술자): [명령 줄]}"""
    res = {}
    cur = None
    name = None
    for line in run(["javap", "-p", "-c", "-s", "-cp", cp, cls]).splitlines():
        mm = MEM.match(line)
        if mm:
            name = mm.group(2)
            cur = None
            continue
        if CTOR.match(line):
            name = "<init>"
            cur = None
            continue
        d = re.match(r"^\s+descriptor: (.*)$", line)
        if d and name:
            cur = (name, d.group(1))
            res[cur] = []
            continue
        if cur and re.match(r"^\s+\d+: ", line):
            res[cur].append(line.strip())
        elif cur and re.match(r"^\s+(Exception table|LineNumberTable|Signature|Exceptions)", line):
            cur = None
    return res


def classify(body):
    nms = [l for l in body if "net/minecraft" in l and "// " in l and re.search(r"invoke", l)]
    branches = sum(1 for l in body if re.search(r": (if\w+|goto|tableswitch|lookupswitch)", l))
    if len(nms) <= 1 and branches == 0 and len(body) <= 14:
        return "넘기기만 함"
    if len(nms) <= 3 and branches <= 3 and len(body) <= 45:
        return "틀로 됨"
    return "손으로"


def nms_calls(body):
    seen = []
    for l in body:
        m = re.search(r"(?:Method|InterfaceMethod) (net/minecraft/[\w/$]+)\.\"?([\w<>$]+)\"?:(\S+)", l)
        if m and m.groups() not in seen:
            seen.append(m.groups())
    return seen


def is_throw_only(body):
    if not any("athrow" in l for l in body):
        return False
    inv = [l for l in body if "invoke" in l and "<init>" not in l]
    return len(inv) == 0


def main():
    ap = argparse.ArgumentParser()
    for a in ("gap", "api", "server", "compat", "out"):
        ap.add_argument("--" + a, required=True)
    ap.add_argument("--src", default="furnace-compat-paper/src")
    a = ap.parse_args()

    rows = [l.rstrip("\n").split("\t") for l in open(a.gap) if l.startswith("MEMBER")]
    gap_cls = sorted({r[1] for r in rows})
    api = parse_sigs(a.api, gap_cls, ["-p", "-s"])

    def abstract(cls, name, desc):
        hdr, mems = api[cls]
        is_if = "interface" in hdr or True
        for mod, n, d in mems:
            if n == name and d == desc:
                if "abstract" in mod:
                    return True
                kind = "interface" if cls in iface else "class"
                return kind == "interface" and not any(k in mod for k in ("default", "static", "private"))
        return False

    iface = set()
    for c in gap_cls:
        out = run(["javap", "-p", "-cp", a.api, c]).splitlines()
        if any(re.match(r"^(public )?(abstract )?(@)?interface ", l) for l in out[:3]):
            iface.add(c)
    targets = [r for r in rows if r[1] in api and abstract(r[1], r[2], r[3])]

    # Craft 구현 클래스 색인
    craft_names = jar_classes(a.server, "org.bukkit.craftbukkit.")
    craft = parse_sigs(a.server, craft_names, ["-p", "-s"])
    sup = {c: supers(h) for c, (h, _) in craft.items()}
    impls = defaultdict(list)  # API 형 -> 구현하는 Craft 클래스

    def closure(c, seen):
        for s in sup.get(c, []):
            if s not in seen:
                seen.add(s)
                closure(s, seen)
        return seen
    for c in craft:
        for s in closure(c, set()):
            impls[s].append(c)

    # compat 쪽 NMS 클래스 몸통 캐시
    cache = {}

    def compat_status(owner, name, desc):
        cls = owner.replace("/", ".")
        if cls not in cache:
            p = os.path.join(a.compat, owner + ".class")
            cache[cls] = bodies(a.compat, cls) if os.path.exists(p) else None
        b = cache[cls]
        if b is None:
            return "클래스 없음"
        # 서술자가 shim 에서 약간 다를 수 있어 이름으로도 찾는다
        hit = b.get((name, desc)) or next((v for (n, d), v in b.items() if n == name), None)
        if hit is None:
            return "없음"
        return "던짐" if is_throw_only(hit) else "구현"

    ccache = {}
    cards = defaultdict(list)
    notfound = []
    stats = defaultdict(int)
    for _, cls, name, desc in targets:
        found = None
        for ic in sorted(impls.get(cls, []), key=lambda x: (x.count("$"), x)):
            if any(n == name and d == desc for _, n, d in craft[ic][1]):
                found = ic
                break
        if not found:
            notfound.append((cls, name, desc))
            continue
        if found not in ccache:
            ccache[found] = bodies(a.server, found)
        body = ccache[found].get((name, desc))
        if not body:
            notfound.append((cls, name, desc))
            continue
        kind = classify(body)
        stats[kind] += 1
        cards[cls].append((name, desc, found, body, kind))

    os.makedirs(a.out, exist_ok=True)
    src_index = {}
    for root, _, fs in os.walk(a.src):
        for f in fs:
            if f.endswith(".java"):
                src_index.setdefault(f[:-5], []).append(os.path.join(root, f))

    def fix_path(craft_cls):
        simple = craft_cls.split(".")[-1].split("$")[0]
        ps = [p for p in src_index.get(simple, []) if "/main/" in p] or src_index.get(simple, [])
        return ps[0] if ps else "(compat 에 같은 이름 파일 없음: 새로 만들 것)"

    for cls, items in sorted(cards.items()):
        path = os.path.join(a.out, cls.replace(".", "/") + ".md")
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w") as f:
            f.write(f"# {cls}\n\n빠진 추상 멤버 {len(items)}개. 몸통은 Paper 서버 jar 의 javap -c 출력(상수 풀 번호 포함).\n\n")
            for name, desc, found, body, kind in items:
                f.write(f"## {name}{desc}\n\n- 분류: **{kind}**\n- Paper 구현: `{found}`\n- 고칠 파일: `{fix_path(found)}`\n")
                calls = nms_calls(body)
                if calls:
                    f.write("- 부르는 NMS 메서드 (shim 상태):\n")
                    for o, n, d in calls:
                        f.write(f"  - `{o}.{n}{d}` — {compat_status(o, n, d)}\n")
                else:
                    f.write("- 부르는 NMS 메서드: 없음\n")
                f.write("\n```\n" + "\n".join(body[:80]) + ("\n... (생략)" if len(body) > 80 else "") + "\n```\n\n")
    with open(os.path.join(a.out, "not-found.tsv"), "w") as f:
        for r in notfound:
            f.write("\t".join(r) + "\n")
    total = len(targets)
    with open(os.path.join(a.out, "SUMMARY.md"), "w") as f:
        f.write(f"# Bukkit API 빠진 추상 멤버 카드 집계\n\n- gap 의 빠진 멤버 {len(rows)}개 중 추상 {total}개\n"
                f"- 카드 {sum(stats.values())}개 ({len(cards)}개 클래스)\n- 몸통 못 찾음 {len(notfound)}개 (not-found.tsv)\n\n")
        for k in ("넘기기만 함", "틀로 됨", "손으로"):
            f.write(f"- {k}: {stats[k]}\n")
    print(open(os.path.join(a.out, "SUMMARY.md")).read())


if __name__ == "__main__":
    main()
