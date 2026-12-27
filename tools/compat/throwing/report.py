#!/usr/bin/env python3
"""던지는 메서드 목록에 까닭(뿌리)을 붙이고 묶음별로 센다. 부르는 것은 run.sh.

report.py <던지는 목록> <body-copies-removed.tsv> <출력 폴더> [--only <이름 앞부분>]
출력: throwing.tsv(전부, 바닐라 이름이 들어가니 커밋·공유 금지), throwing-public.tsv(CraftBukkit·Paper 내부만, 바닐라 이름은 가림)
"""
import collections, re, sys
from pathlib import Path


def group(member):
    p = member.split("#")[0].split("/")[:-1]
    if p[0] == "net":
        return "net/minecraft"
    return "/".join(p[:5] if p[0] in ("io", "ca") else p[:4])


def last_cause(member, removed):
    """막는 것을 따라가 처음 막힌 까닭을 찾는다."""
    seen, why = set(), ("몸통 복사 후보가 아님", "")
    while member in removed and member not in seen:
        seen.add(member)
        why = removed[member]
        member = why[1]
    return why


def hide(text):
    """바닐라 이름을 가린다. 설명자는 인자 수만 남긴다."""
    m = re.match(r"([^#(]+)([#.])([^(:]+)(\(.*)?", text)
    if not m:
        return re.sub(r"(net/minecraft|com/mojang)/[\w/$]+", "바닐라 내부 클래스", text)
    owner, dot, name, desc = m.groups()
    if owner.startswith(("net/minecraft", "com/mojang")):
        return "바닐라 내부 멤버"
    if desc and re.search(r"net/minecraft|com/mojang", desc):
        args = re.findall(r"\[*(?:L[^;]+;|[ZBCSIJFD])", desc[1:desc.index(")")])
        desc = f"(인자 {len(args)}개)"
    return owner + dot + name + (desc or "")


def main():
    listing, removed_file, out = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
    only = sys.argv[sys.argv.index("--only") + 1] if "--only" in sys.argv else ""
    removed = {}
    for line in removed_file.read_text(encoding="utf-8").splitlines():
        if not line.startswith("#"):
            p = line.split("\t")
            removed[p[0]] = (p[1], p[2] if len(p) > 2 else "")
    rows, counts, roots = [], collections.Counter(), collections.Counter()
    trapped = {l.split("#")[0] for l in listing.read_text(encoding="utf-8").splitlines() if l.endswith("\tclinit")}
    for line in listing.read_text(encoding="utf-8").splitlines():
        member, kind = line.split("\t")
        if kind == "syn" or not member.startswith(only):
            continue
        why = last_cause(member, removed)
        if member not in removed and member.split("#")[0] in trapped:
            why = ("클래스 준비가 던짐(값 없는 static)", member.split("#")[0])
        rows.append((member, kind, group(member), why[0], why[1]))
        if kind == "m":
            counts[group(member)] += 1
            roots[why] += 1
    head = "member\tkind\tgroup\treason\troot\n"
    (out / "throwing.tsv").write_text(head + "".join("\t".join(r) + "\n" for r in rows), encoding="utf-8")
    (out / "throwing-public.tsv").write_text(head + "".join(
        "\t".join((hide(m), k, g, r, hide(b))) + "\n" for m, k, g, r, b in rows if g != "net/minecraft"), encoding="utf-8")
    print("늘 던지는 메서드", sum(counts.values()))
    for g, n in counts.most_common():
        print(f"{n:6} {g}")
    print("뿌리(풀면 많이 풀리는 순)")
    for (r, b), n in roots.most_common(25):
        print(f"{n:6} {r} | {b}")


main()
