#!/usr/bin/env python3
"""Paper API 대비 호환 계층에 없는 공개 멤버 격차 목록을 만든다.

사용: api-gap.py <paper-api.jar> <compat 클래스 폴더 또는 jar>... [--out gap.tsv] [--prefix org.bukkit.entity.]
  - Paper API jar 의 공개 클래스·멤버(javap -s)와 호환 계층 결과물을 비교한다.
  - 멤버는 이름+서술자로 맞추고, 호환 계층 안의 상위 타입(extends/implements)까지 따라가 상속된 것은 있는 것으로 본다.
  - 출력(tsv): 종류(CLASS|MEMBER)<TAB>클래스<TAB>멤버<TAB>서술자. 클래스 단위로 정렬한다.
  - 주의: 컴파일된 호환 계층 클래스 폴더만 보므로, 생성 껍데기·다른 모듈이 채우는 클래스는 '없음'으로 나올 수 있다(첫 묶음 전에 확인).
  - 한계: 서술자 지움(erasure) 기준이라 제네릭 차이는 못 본다. 기본 메서드(default)·정적 메서드도 센다.
"""
import os
import re
import subprocess
import sys
import tempfile
import zipfile
from collections import defaultdict


def class_names(path):
    names = []
    if os.path.isdir(path):
        for root, _, files in os.walk(path):
            for f in files:
                if f.endswith(".class"):
                    rel = os.path.relpath(os.path.join(root, f), path)
                    names.append(rel[:-6].replace(os.sep, "/"))
    else:
        with zipfile.ZipFile(path) as z:
            names = [n[:-6] for n in z.namelist() if n.endswith(".class")]
    return names


def javap(cp, names):
    """javap -s -public 결과를 {클래스(.): (헤더 줄, {(이름, 서술자)})} 로 돌려준다."""
    out = {}
    cmd0 = ["javap", "-s", "-public", "-cp", cp]
    for i in range(0, len(names), 400):
        chunk = [n.replace("/", ".") for n in names[i:i + 400]]
        r = subprocess.run(cmd0 + chunk, capture_output=True, text=True)
        cur = None
        pending = None
        for line in r.stdout.splitlines():
            if line.startswith("Compiled from"):
                continue
            m = re.match(r"^(?:public |protected )?(?:abstract |final |static |sealed |non-sealed )*"
                         r"(class|interface|enum|@interface|record) ([\w.$]+)(.*)\{$", line)
            if m and not line.startswith(" "):
                cur = m.group(2)
                out[cur] = (m.group(3), set())
                continue
            if cur is None:
                continue
            ms = re.match(r"^  (?:public |protected |static |final |abstract |default |native |synchronized )*"
                          r"(?:<[^>]*>\s*)?[\w.$\[\]<>?, &]+? ([\w$]+)\(.*\)(?: throws [\w.$, ]+)?;$", line)
            if ms:
                pending = ms.group(1)
                continue
            mc = re.match(r"^  (?:public |protected )(?:static |final |abstract )*([\w.$]+)\(.*\)(?: throws [\w.$, ]+)?;$", line)
            if mc:
                pending = "<init>"
                continue
            md = re.match(r"^\s+descriptor: (.*)$", line)
            if md and pending:
                out[cur][1].add((pending, md.group(1)))
                pending = None
            elif md:
                pending = None
    return out


def supers(header):
    h = re.sub(r"<[^<>]*>", "", header)
    h = re.sub(r"<[^<>]*>", "", h)
    res = []
    for kw in ("extends", "implements"):
        m = re.search(kw + r"\s+([\w.$, ]+?)(?=\s+implements|\s+permits|\s*$)", h)
        if m:
            res += [s.strip() for s in m.group(1).split(",") if s.strip()]
    return res


def main():
    args = sys.argv[1:]
    out_path = None
    prefix = None
    while "--out" in args:
        i = args.index("--out")
        out_path = args[i + 1]
        del args[i:i + 2]
    while "--prefix" in args:
        i = args.index("--prefix")
        prefix = args[i + 1]
        del args[i:i + 2]
    api_jar, compat = args[0], args[1:]
    # 익명 클래스(Foo$1)는 구현 세부라 뺀다
    api_names = [n for n in class_names(api_jar)
                 if not n.startswith("META-INF") and not re.search(r"\$\d+$", n)]
    if prefix:
        api_names = [n for n in api_names if n.replace("/", ".").startswith(prefix)]
    comp_names = {}
    for c in compat:
        for n in class_names(c):
            comp_names.setdefault(n, c)
    cp_compat = os.pathsep.join(compat)
    present = [n for n in api_names if n in comp_names]
    api = javap(api_jar, api_names)
    comp = javap(cp_compat, list(comp_names.keys()))

    def has(cls, mem, seen=None):
        seen = seen or set()
        if cls in seen or cls not in comp:
            return False
        seen.add(cls)
        if mem in comp[cls][1]:
            return True
        return any(has(s, mem, seen) for s in supers(comp[cls][0]))

    rows = []
    for n in sorted(api_names):
        dn = n.replace("/", ".")
        if n not in comp_names:
            rows.append(("CLASS", dn, "", ""))
            continue
        if dn not in api or dn not in comp:
            continue
        for mem in sorted(api[dn][1]):
            if not has(dn, mem):
                rows.append(("MEMBER", dn, mem[0], mem[1]))
    text = "\n".join("\t".join(r) for r in rows) + "\n"
    if out_path:
        with open(out_path, "w") as f:
            f.write(text)
    else:
        sys.stdout.write(text)
    nc = sum(1 for r in rows if r[0] == "CLASS")
    print(f"없는 클래스 {nc}, 없는 멤버 {len(rows) - nc}, 비교한 클래스 {len(present)}", file=sys.stderr)


if __name__ == "__main__":
    main()
