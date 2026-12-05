#!/usr/bin/env python3
"""두 .ports 파일(기준·PR)을 견줘 PR 에서 새로 생긴 멤버 줄을 '파일<TAB>NMS 클래스<TAB>줄' 로 낸다. 사용: new-lines.py <이름> <기준 파일|-> <PR 파일>"""
import sys
def lines(path):
    out, cls = set(), None
    if path == '-': return out
    for raw in open(path, encoding='utf-8'):
        s = raw.strip()
        if not s or s.startswith('#'): continue
        if s.startswith('class '): cls = s.split()[1]; continue
        if ' -> ' in s and cls: out.add((cls, s))
    return out
name, base, head = sys.argv[1:4]
old = lines(base)
for cls, s in sorted(lines(head) - old): print(f"{name}\t{cls}\t{s}")
