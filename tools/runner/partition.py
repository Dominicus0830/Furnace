#!/usr/bin/env python3
"""남은 작업을 갈래마다 겹치지 않는 클래스 목록으로 나눈다(작업 방식 평가 12-16 4번 — 갈래를 "영역"이 아니라 "파일 주인"으로).
같은 바깥 클래스(안쪽 클래스 포함)의 일은 한 갈래에만 간다. 무게(더 풀리는 수·플러그인 jar 수)가 고르게 되게 큰 것부터 가벼운 갈래에 넣는다.

사용: python3 -I partition.py <갈래 수> <출력 폴더> [--roots roots-greedy.tsv] [--api compat-h4-report.md] [--pin 클래스=갈래 ...]
  --roots: NMS 막는 멤버 표(열: 차례, 더 풀림, 누적, 틀, 원인, 막는 멤버 소유.이름:서술자) — 무게 = 더 풀림
  --api:   compatReport 보고서 3절(없는 Bukkit 계열 클래스, 무게 = jar 수)·4절(없는 멤버, 무게 = jar 수)
  --pin:   이 클래스는 이 갈래에(예: org.bukkit.Server=1). 큰 공용 파일을 한 갈래가 맡게 할 때.
출력: <출력 폴더>/lane-<k>.tsv(클래스·무게·일 목록), <출력 폴더>/INDEX.md(갈래별 클래스 수·무게, 클래스 → 갈래 표).
이름 든 결과라 저장소에 넣지 않는다(Mojang 이름).
"""
import argparse, collections, os, re

ap = argparse.ArgumentParser()
ap.add_argument('lanes', type=int)
ap.add_argument('out')
ap.add_argument('--roots')
ap.add_argument('--api')
ap.add_argument('--pin', nargs='*', default=[])
a = ap.parse_args()

def outer(cls):
    cls = cls.replace('/', '.')
    return cls.split('$')[0]

work = collections.defaultdict(list)     # 바깥 클래스 → [(무게, 출처, 한 줄)]
if a.roots:
    for l in open(a.roots, encoding='utf-8'):
        p = l.rstrip('\n').split('\t')
        if len(p) < 6 or l.startswith('#'): continue
        m = p[5]; owner = m.split('.', 1)[0] if '.' in m.split(':')[0] else m
        owner = m[:m.rfind('.', 0, m.find(':') if ':' in m else len(m))] if ':' in m else m.rsplit('.', 1)[0]
        work[outer(owner)].append((int(p[1] or 0), 'nms', m))
if a.api:
    t = open(a.api, encoding='utf-8').read()
    def section(n):
        i = t.find(f'## {n}.'); j = t.find('\n## ', i + 5)
        return t[i:j if j > 0 else None] if i >= 0 else ''
    for m in re.finditer(r'^\| `([^`]+)` \| (\d+) \|', section(3), re.M):
        work[outer(m.group(1))].append((int(m.group(2)), 'api-class', m.group(1)))
    for m in re.finditer(r'^\| `([^`#]+)#([^`]+)` \| (\d+) \|', section(4), re.M):
        work[outer(m.group(1))].append((int(m.group(3)), 'api-member', m.group(1) + '#' + m.group(2)))

pins = {}
for s in a.pin:
    c, k = s.rsplit('=', 1); pins[outer(c)] = int(k)

load = [0] * (a.lanes + 1); lane_of = {}
items = sorted(work.items(), key=lambda kv: -sum(w for w, _, _ in kv[1]))
for c, lst in items:
    w = sum(x[0] for x in lst)
    k = pins.get(c) or min(range(1, a.lanes + 1), key=lambda i: load[i])
    lane_of[c] = k; load[k] += w

os.makedirs(a.out, exist_ok=True)
for k in range(1, a.lanes + 1):
    with open(f'{a.out}/lane-{k}.tsv', 'w', encoding='utf-8') as f:
        f.write('클래스\t무게\t출처\t일\n')
        for c, lst in items:
            if lane_of[c] != k: continue
            for w, src, line in sorted(lst, key=lambda x: -x[0]):
                f.write(f'{c}\t{w}\t{src}\t{line}\n')
with open(f'{a.out}/INDEX.md', 'w', encoding='utf-8') as f:
    f.write(f'# 갈래 나누기 ({a.lanes}갈래, 클래스 {len(work)}개)\n\n같은 바깥 클래스의 일은 한 갈래에만 있다. 남의 클래스가 필요하면 고치지 말고 그 갈래에 넘긴다.\n\n')
    f.write('| 갈래 | 클래스 | 일 | 무게 |\n|---|--:|--:|--:|\n')
    for k in range(1, a.lanes + 1):
        cs = [c for c in lane_of if lane_of[c] == k]
        f.write(f'| {k} | {len(cs)} | {sum(len(work[c]) for c in cs)} | {load[k]} |\n')
    f.write('\n## 클래스 → 갈래\n\n| 클래스 | 갈래 | 무게 |\n|---|--:|--:|\n')
    for c, lst in items:
        f.write(f'| `{c}` | {lane_of[c]} | {sum(x[0] for x in lst)} |\n')
print('\n'.join(f'갈래 {k}: 무게 {load[k]}' for k in range(1, a.lanes + 1)))
