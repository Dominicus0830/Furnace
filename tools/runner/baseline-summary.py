#!/usr/bin/env python3
"""러너 관문: Craft 진짜 몸통 표(craft-live-api-methods) 다시 쓴 결과를 PR 댓글용으로 요약한다.
사용: baseline-summary.py <옛 표> <새 표> <새 집합 tsv> <러너 캐시 tsv> [--update-cache]
 - 줄어든 클래스(수가 줄거나, 같은 수인데 지문이 바뀜, 사라짐)가 있으면 종료 코드 1 (조용히 덮어쓰지 않는다).
 - 늘어난 클래스는 메서드 이름(API 서술자뿐, Mojang 이름 없음)까지: 캐시에 옛 표의 같은 줄이 있을 때만 정확히, 없으면 수만.
"""
import sys

def read_table(p):
    out = {}
    for raw in open(p, encoding="utf-8"):
        l = raw.strip()
        if not l or l.startswith("#"): continue
        k, v = l.split(" ", 1)
        out[k] = v
    return out

def read_sets(p):
    out = {}
    try:
        for l in open(p, encoding="utf-8"):
            f = l.rstrip("\n").split("\t")
            if len(f) >= 3: out[f[0]] = (f[1], set(f[2].split(" ")) if f[2] else set())
    except FileNotFoundError:
        pass
    return out

old, new = read_table(sys.argv[1]), read_table(sys.argv[2])
sets, cache = read_sets(sys.argv[3]), read_sets(sys.argv[4])
lost, grown, same = [], [], 0
for k in sorted(set(old) | set(new)):
    o, n = old.get(k), new.get(k)
    if o == n: same += 1; continue
    short = k.rsplit("/", 1)[-1]
    if n is None: lost.append((short, "표에서 사라짐", [], [])); continue
    on = int(o.split()[0]) if o else 0
    nn = int(n.split()[0])
    add = rem = None
    if k in sets and k in cache and cache[k][0] == o:
        add = sorted(sets[k][1] - cache[k][1]); rem = sorted(cache[k][1] - sets[k][1])
    elif k in sets and o is None:
        add = sorted(sets[k][1]); rem = []
    if nn < on or (nn == on and o is not None): lost.append((short, f"{on} → {nn}", add, rem))
    else: grown.append((short, f"{on} → {nn}", add, rem))

def fmt(rows, limit=30):
    out = []
    for short, cnt, add, rem in rows[:limit]:
        names = ""
        if add: names += " +" + ", ".join(a.split("(")[0] for a in add[:12]) + (" …" if len(add) > 12 else "")
        if rem: names += " −" + ", ".join(a.split("(")[0] for a in rem[:12]) + (" …" if len(rem) > 12 else "")
        out.append(f"- `{short}` {cnt}{names}")
    if len(rows) > limit: out.append(f"- … 외 {len(rows) - limit}개 클래스")
    return "\n".join(out)

lines = [f"**Craft 진짜 몸통 표** — 바뀐 클래스 {len(lost) + len(grown)}개 (그대로 {same}개)"]
if grown: lines += ["", f"늘어남 {len(grown)}개 클래스 (의도한 메서드 추가면 정상):", fmt(grown)]
if lost: lines += ["", f"⚠ **줄어듦·바뀜 {len(lost)}개 클래스 — 표를 덮어쓰지 않았다**(몸통이 껍데기나 추상으로 돌아갔는지 확인):", fmt(lost)]
if not grown and not lost: lines += ["", "바뀐 것 없음."]
print("\n".join(lines))
if "--update-cache" in sys.argv and not lost:
    with open(sys.argv[4], "w", encoding="utf-8") as f:
        for k in sorted(sets): f.write(f"{k}\t{sets[k][0]}\t{' '.join(sorted(sets[k][1]))}\n")
sys.exit(1 if lost else 0)
