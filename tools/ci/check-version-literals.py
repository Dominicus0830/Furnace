#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""마인크래프트 판에 따라 바뀌는 값이 코드·문구에 박혀 있는지 검사한다. 값은 gradle/minecraft.properties 한 곳에서만 정한다(GameVersion).

  python3 -I tools/ci/check-version-literals.py              # 검사(종료 코드 0 = 통과, 1 = 위반)
  python3 -I tools/ci/check-version-literals.py --self-test  # 이 검사 자신의 시험

보는 것:
  1. tools/ci/version-values.tsv 에 지금 판의 줄이 있고 gradle/minecraft.properties 와 같은가. 판을 올리면 이 줄부터 새로 찾아 적어야 한다.
     두 판의 매핑 지문·접미사 같은 값이 겹치면(옛 값을 베낀 것) 실패한다.
  2. furnace-*/src/{main,shimgen} 의 Java 코드(주석 제외)에 표의 판 이름·접미사·지문이 문자열로, 프로토콜·데이터 버전이 숫자로 있는가.
  3. 운영자 문구({furnace-lang,furnace-compat-lang}/*.properties)에 그 값이 있는가. 문구에는 {mc}·{craft}·{data} 를 쓴다.
알려진 한계: "21" 과 "1" 처럼 쪼개 적은 판 번호는 못 잡는다(플러그인 api-version 상한은 PluginApiVersionTest 가 본다).
예외는 tools/ci/version-literals.allow 에 "경로<탭>줄에 들어 있는 글귀<탭>이유" 로 적는다. 안 쓰이는 예외도 실패다.
"""
import glob, os, re, sys

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
TOKEN = re.compile(r'"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])*\'|//[^\n]*|/\*.*?\*/', re.S)
COLUMNS = ("mc.version", "mc.protocol", "mc.dataVersion", "mc.craftPackageSuffix", "mc.packFormat.data", "mc.paperMappings")


def rows(text):
    return [l.split("\t") for l in text.splitlines() if l.strip() and not l.startswith("#")]


def props(text):
    return dict(l.split("=", 1) for l in text.splitlines() if "=" in l and not l.startswith("#"))


def check_table(table, now):
    bad = []
    cur = [r for r in table if r[0] == now["mc.version"]]
    if not cur:
        return [f"tools/ci/version-values.tsv 에 {now['mc.version']} 줄이 없다"]
    for name, value in zip(COLUMNS, cur[0]):
        if now.get(name) != value:
            bad.append(f"{name}: minecraft.properties 는 {now.get(name)}, version-values.tsv 의 {cur[0][0]} 줄은 {value}")
    prints = [r[5] for r in table if r[5] != "-"]   # 1.21.5 부터 Paper 에 값이 없다
    if len(set(prints)) != len(prints):
        bad.append("version-values.tsv 의 paperMappings 가 두 판에서 같다 — 옛 판의 값을 베꼈다")
    return bad


def patterns(table, now=None):
    """(문자열에서 찾을 것, 코드의 숫자로 찾을 것). 내려받기 해시(7 칸부터)는 코드에 한 번 적는 값이라 지금 판이 아닌 것만 찾는다."""
    words = [re.escape(r[0]) for r in table] + [re.escape(r[3]) for r in table] + [r[5] for r in table if r[5] != "-"]
    words += [h for r in table if r[0] != now for h in r[6:]]
    nums = [n for r in table for n in (r[1], r[2])]
    return re.compile(r"(?<![\w.])(?:" + "|".join(words) + r")(?![\w]|\.\d)"), re.compile(r"(?<![\w.$])(?:" + "|".join(nums) + r")(?![\w.])")


def java_hits(text, word, num):
    """(줄 번호, 걸린 값) — 주석은 지우고, 문자열은 판 이름만, 나머지 코드는 숫자만 본다."""
    hits = []
    pos = 0
    line = lambda at: text.count("\n", 0, at) + 1
    while True:
        m = TOKEN.search(text, pos)
        end = m.start() if m else len(text)
        for h in num.finditer(text, pos, end):
            hits.append((line(h.start()), h.group()))
        if not m:
            break
        pos = m.end()
        if m.group() == '"""':       # 글 묶음
            close = text.find('"""', pos)
            pos = len(text) if close < 0 else close + 3
        if m.group()[0] == '"':
            for h in word.finditer(text, m.start(), pos):
                hits.append((line(h.start()), h.group()))
    return hits


def lang_hits(text, word, num):
    return [(n, h.group()) for n, l in enumerate(text.splitlines(), 1) if not l.startswith("#") and "=" in l
            for p in (word, num) for h in p.finditer(l.split("=", 1)[1])]


def scan(files, table, allow, now=None):
    word, num = patterns(table, now)
    bad, used = [], set()
    for rel, text in files:
        hits = (java_hits if rel.endswith(".java") else lang_hits)(text, word, num)
        lines = text.splitlines()
        for n, value in hits:
            raw = lines[n - 1]
            ok = [i for i, (p, part, _) in enumerate(allow) if p == rel and part in raw]
            if ok:
                used.update(ok)
            else:
                bad.append(f"{rel}:{n}: {value} — GameVersion 이나 {{mc}} 자리를 쓴다: {raw.strip()[:140]}")
    bad += [f"version-literals.allow: 안 쓰이는 예외 {a[0]} / {a[1]}" for i, a in enumerate(allow) if i not in used]
    return bad


def self_test():
    t = rows("1.21.1\t767\t3955\tv1_21_R1\t48\taaaa\n1.21.3\t768\t4082\tv1_21_R2\t57\tbbbb")
    now = dict(zip(COLUMNS, t[1]))
    assert check_table(t, now) == []
    assert check_table(t[:1], now) and check_table(t, dict(now, **{"mc.paperMappings": "aaaa"}))
    assert check_table([t[0], t[1][:5] + ["aaaa"]], dict(now, **{"mc.paperMappings": "aaaa"}))
    def java(s): return [v for _, v in java_hits(s, *patterns(t))]
    assert java('int a = 3955; // 767\n/* "1.21.1" */ String s = "v1_21_R1";') == ["3955", "v1_21_R1"]
    assert java('x("1.21.11 1.21.1.2 11.21.1", 3955L, a.b3955, "3955", 0.767)') == []
    assert java('f("""\n a 1.21.1 b\n""", 768)') == ["1.21.1", "768"]
    assert java('char c = \'"\'; String u = "// 1.21.3"; int p = 767;') == ["1.21.3", "767"]
    assert lang_hits("# 1.21.1\na.b=on 1.21.1 (3955) {mc}", *patterns(t)) == [(2, "1.21.1"), (2, "3955")]
    f = [("A.java", 'a("1.21.1");')]
    assert len(scan(f, t, [])) == 1 and scan(f, t, [("A.java", "a(", "까닭")]) == []
    assert len(scan([], t, [("A.java", "a(", "까닭")])) == 1
    h = rows("1.21.1\t767\t3955\tv1_21_R1\t48\taaaa\tcccc\tdddd\n1.21.3\t768\t4082\tv1_21_R2\t57\tbbbb\teeee\tffff")
    f = [("A.java", 'a("eeee");\nb("dddd");')]
    assert [b.split(":")[1] for b in scan(f, h, [], "1.21.3")] == ["2"]
    print("자체 시험 통과")


def main():
    if "--self-test" in sys.argv:
        return self_test()
    read = lambda p: open(os.path.join(ROOT, p), encoding="utf-8").read()
    table = rows(read("tools/ci/version-values.tsv"))
    allow = rows(read("tools/ci/version-literals.allow"))
    if any(len(a) != 3 or not a[2].strip() for a in allow):
        print("version-literals.allow: 줄은 경로<탭>글귀<탭>이유 여야 한다"); sys.exit(1)
    paths = [p for part in ("main", "shimgen") for p in glob.glob(os.path.join(ROOT, "furnace-*", "src", part, "java", "**", "*.java"), recursive=True)]
    paths += glob.glob(os.path.join(ROOT, "furnace-*", "src", "main", "resources", "furnace*-lang", "*.properties"))
    paths = [p for p in paths if os.sep + "furnace-datafix" + os.sep not in p]   # 가져온 PaperMC DataConverter(판 번호 표가 본문이다)
    files = [(os.path.relpath(p, ROOT).replace(os.sep, "/"), open(p, encoding="utf-8").read()) for p in sorted(paths)]
    now = props(read("gradle/minecraft.properties"))
    bad = check_table(table, now) + scan(files, table, allow, now["mc.version"])
    for b in bad:
        print(b)
    print(f"판 값 검사: 파일 {len(files)}개, 위반 {len(bad)}건")
    sys.exit(1 if bad else 0)


if __name__ == "__main__":
    main()
