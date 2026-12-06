#!/usr/bin/env python3
"""기준 커밋과 작업 트리의 shimspec(*.spec)을 견줘 새로 생긴 '=> server' 필드 리다이렉트 줄을 '파일<TAB>NMS 클래스<TAB>줄' 로 낸다
(FieldProof.java check 입력). 클래스 블록이 다른 .spec 파일로 옮겨 간 줄은 새 줄로 보지 않는다(클래스·줄로 견준다).
사용: new-redirects.py <기준 커밋> <shimspec 폴더(저장소 뿌리 기준 상대 경로)>"""
import os, subprocess, sys

def parse(name, text, out):
    cls = None
    for raw in text.splitlines():
        s = raw.split('#', 1)[0]
        t = s.strip()
        if t.startswith('class '): cls = t.split()[1]; continue
        if cls is None or not s.startswith(' ') or ' => ' not in t: continue
        w = t.split()
        if len(w) < 3 or w[1] != '=>' or not (w[2] == 'server' or w[2].startswith('server=')): continue
        out.append((name, cls, raw.strip()))

base, d = sys.argv[1], sys.argv[2].rstrip('/')
old = []
ls = subprocess.run(['git', 'ls-tree', '--name-only', f'{base}:{d}'], capture_output=True, text=True)
for f in ls.stdout.split():
    if f.endswith('.spec'):
        parse(f, subprocess.run(['git', 'show', f'{base}:{d}/{f}'], capture_output=True, text=True).stdout, old)
new = []
for f in sorted(os.listdir(d)):
    if f.endswith('.spec'):
        with open(os.path.join(d, f), encoding='utf-8') as fh: parse(f, fh.read(), new)
seen = {(c, l) for _, c, l in old}
for f, c, l in new:
    if (c, l) not in seen: print(f'{f}\t{c}\t{l}')
