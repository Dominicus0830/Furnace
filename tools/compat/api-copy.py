#!/usr/bin/env python3
"""Paper API 소스 jar 에서 서버 구현 없이 닫힌 코드(열거형·표시·값 클래스·이벤트)를 호환 계층에 그대로 복사한다.

사용:
  api-copy.py classes <api-gap.tsv> <paper-api-sources 폴더> <compat src/main/java> [--list out.txt]
  api-copy.py nested <api-gap.tsv> <paper-api-sources 폴더> <compat src/main/java> [--list out.txt]
    - 이미 있는 바깥 타입에 빠진 중첩 열거형·클래스·표시를 끼워 넣는다(`// api-copy:begin 이름` ~ `// api-copy:end 이름` 표지로 감싼다).
  api-copy.py members <api-gap.tsv> <paper-api.jar> <paper-api-sources 폴더> <compat src/main/java> [--list out.txt] [--only 클래스,...]
    - 이미 있는 클래스에 빠진 구체·정적·기본(default) 메서드·생성자 소스를 Paper 소스에서 그대로 끼워 넣는다(추상은 건너뜀).
      표지는 `// api-copy:begin m<번호>`. 컴파일 안 되는 것은 nested-prune 으로 걷어낸다.
  api-copy.py nested-prune <gradle 컴파일 로그> <compat src/main/java> <중첩 목록 파일>
    - 오류가 난 줄이 든 표지 블록을 걷어낸다. 걷어낸 수를 출력.
  api-copy.py nested-finish <compat src/main/java> <중첩 목록 파일>
    - 표지 줄을 지운다.
  api-copy.py prune <gradle 컴파일 로그> <compat src/main/java> <복사 목록 파일>
    - 컴파일 로그에서 오류가 난 '복사한' 파일을 지우고 목록에서도 뺀다(고정점 반복용). 지운 파일 수를 출력.
인터페이스(서버 구현이 필요한 것)·package-info·클래스 로더는 건드리지 않는다.
이미 있는 파일은 덮어쓰지 않는다.
"""
import os
import re
import sys

SKIP = {
    "org.bukkit.plugin.java.JavaPluginLoader",
    "org.bukkit.plugin.java.PluginClassLoader",
    "org.bukkit.plugin.java.LibraryLoader",
}


def decl_kind(src):
    s = re.sub(r"/\*.*?\*/", "", src, flags=re.S)
    s = re.sub(r"//[^\n]*", "", s)
    m = re.search(r"^(?:public\s+)?(?:(?:abstract|final|sealed|non-sealed|static)\s+)*(@interface|interface|enum|class|record)\s", s, re.M)
    return m.group(1) if m else None


def cmd_classes(gap, srcdir, out, listfile):
    names = []
    for line in open(gap, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        if p[0] == "CLASS" and "$" not in p[1]:
            names.append(p[1])
    copied = []
    for c in sorted(set(names)):
        if c in SKIP or c.endswith("package-info"):
            continue
        rel = c.replace(".", "/") + ".java"
        sp = os.path.join(srcdir, rel)
        dp = os.path.join(out, rel)
        if not os.path.exists(sp) or os.path.exists(dp):
            continue
        text = open(sp, encoding="utf-8").read()
        k = decl_kind(text)
        if k in (None, "interface"):
            continue
        os.makedirs(os.path.dirname(dp), exist_ok=True)
        with open(dp, "w", encoding="utf-8") as f:
            f.write(text)
        copied.append(rel)
    if listfile:
        with open(listfile, "w") as f:
            f.write("\n".join(copied) + "\n")
    print("복사", len(copied))


def cmd_prune(log, out, listfile):
    listed = set(l.strip() for l in open(listfile) if l.strip())
    bad = set()
    for line in open(log, encoding="utf-8", errors="replace"):
        m = re.match(r"^(?:e: )?(?:file://)?(/\S+?\.java):\d+(?::\d+)?:? (?:error|오류)", line)
        if m:
            p = m.group(1)
            i = p.find("src/main/java/")
            if i >= 0:
                rel = p[i + len("src/main/java/"):]
                if rel in listed:
                    bad.add(rel)
    for rel in bad:
        os.remove(os.path.join(out, rel))
        listed.discard(rel)
    with open(listfile, "w") as f:
        f.write("\n".join(sorted(listed)) + "\n")
    print("삭제", len(bad))


def strip_noncode(src):
    """문자열·주석을 같은 길이의 공백으로 바꿔 괄호 맞추기에 쓴다."""
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith("//", i):
            j = src.find("\n", i)
            j = n if j < 0 else j
            out.append(" " * (j - i)); i = j
        elif src.startswith("/*", i):
            j = src.find("*/", i + 2)
            j = n if j < 0 else j + 2
            out.append("".join(ch if ch == "\n" else " " for ch in src[i:j])); i = j
        elif src.startswith('"""', i):
            j = src.find('"""', i + 3)
            j = n if j < 0 else j + 3
            out.append("".join(ch if ch == "\n" else " " for ch in src[i:j])); i = j
        elif c == '"' or c == "'":
            j = i + 1
            while j < n and src[j] != c:
                j += 2 if src[j] == "\\" else 1
            j = min(j + 1, n)
            out.append(c + " " * (j - i - 2) + c if j - i >= 2 else c); i = j
        else:
            out.append(c); i += 1
    return "".join(out)


def extract_nested(text, name):
    """Paper 소스에서 깊이 1 중첩 타입 `name` 의 (머리 주석·표시 포함) 소스 줄 덩어리를 돌려준다."""
    clean = strip_noncode(text)
    lines = text.split("\n")
    clines = clean.split("\n")
    pat = re.compile(r"^\s+(?:(?:public|protected|private|static|final|abstract|sealed|non-sealed)\s+)*(?:@interface|interface|enum|class|record)\s+" + re.escape(name) + r"\b")
    for idx, cl in enumerate(clines):
        if pat.match(cl):
            break
    else:
        return None, None
    # 깊이 확인: 앞 줄들의 중괄호 균형이 1 이어야 한다
    depth = sum(l.count("{") - l.count("}") for l in clines[:idx])
    if depth != 1:
        return None, None
    start = idx
    while start > 0:
        prev = lines[start - 1].strip()
        if prev.startswith("@") or prev.startswith("*") or prev.startswith("/**") or prev.startswith("/*") or prev.endswith("*/"):
            start -= 1
        else:
            break
    d = 0
    end = None
    for j in range(idx, len(clines)):
        d += clines[j].count("{") - clines[j].count("}")
        if d == 0 and "{" in "".join(clines[idx:j + 1]):
            end = j
            break
    if end is None:
        return None, None
    return "\n".join(lines[start:end + 1]), idx


IMPORT = re.compile(r"^import\s+(static\s+)?([\w.]+)(\.\*)?;", re.M)


def cmd_nested(gap, srcdir, out, listfile):
    by_outer = {}
    for line in open(gap, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        if p[0] == "CLASS" and "$" in p[1] and p[1].count("$") == 1:
            o, n = p[1].split("$")
            if n[0].isdigit():
                continue
            by_outer.setdefault(o, []).append(n)
    done = []
    for o, ns in sorted(by_outer.items()):
        rel = o.replace(".", "/") + ".java"
        dp = os.path.join(out, rel)
        sp = os.path.join(srcdir, rel)
        if not os.path.exists(dp) or not os.path.exists(sp):
            continue
        ptext = open(sp, encoding="utf-8").read()
        ctext = open(dp, encoding="utf-8").read()
        blocks = []
        for n in ns:
            blk, _ = extract_nested(ptext, n)
            if blk is None:
                continue
            if re.search(r"^\s+(?:public\s+)?(?:static\s+)?interface\s+" + re.escape(n) + r"\b", blk, re.M):
                continue
            blocks.append((n, blk))
        if not blocks:
            continue
        # 필요한 import 를 합친다(같은 단순 이름이 이미 있으면 건너뜀)
        have = set(m.group(2).split(".")[-1] for m in IMPORT.finditer(ctext) if not m.group(3))
        have_full = set(m.group(0) for m in IMPORT.finditer(ctext))
        add = []
        for m in IMPORT.finditer(ptext):
            simple = m.group(2).split(".")[-1]
            if m.group(0) in have_full or (not m.group(3) and simple in have):
                continue
            add.append(m.group(0))
        idx = ctext.rstrip().rfind("}")
        body = ""
        for n, blk in blocks:
            body += "\n    // api-copy:begin " + n + "\n" + blk + "\n    // api-copy:end " + n + "\n"
        new = ctext[:idx] + body + ctext[idx:]
        if add:
            m = re.search(r"^package [^;]+;\n", new, re.M)
            new = new[:m.end()] + "\n" + "\n".join(x + " // api-copy:import" for x in add) + new[m.end():]
        open(dp, "w", encoding="utf-8").write(new)
        for n, _ in blocks:
            done.append(o + "$" + n)
    if listfile:
        open(listfile, "w").write("\n".join(done) + "\n")
    print("끼워 넣음", len(done))


def javap_flags(jar, classes):
    """{(클래스, 이름, 서술자): 추상 여부} — Paper API jar 에서."""
    import subprocess
    res = {}
    cls = sorted(classes)
    for i in range(0, len(cls), 100):
        r = subprocess.run(["javap", "-public", "-protected", "-s", "-cp", jar] + cls[i:i + 100], capture_output=True, text=True)
        cur = None
        pend = None
        for line in r.stdout.splitlines():
            m = re.match(r"^(?:public |protected )?(?:abstract |final |static |sealed |non-sealed )*(?:class|interface|enum|@interface|record) ([\w.$]+)", line)
            if m and not line.startswith(" "):
                cur = m.group(1)
                continue
            if cur is None:
                continue
            ms = re.match(r"^  (.*?)\(.*\);$", line)
            if ms:
                pend = ms.group(1)
                continue
            md = re.match(r"^    descriptor: (\S+)", line)
            if md and pend is not None:
                words = pend.split()
                name = words[-1]
                nm = name.split(".")[-1]
                if "static" in words and nm == cur.split(".")[-1].split("$")[-1] and False:
                    pass
                is_ctor = (len(words) >= 1 and name == cur) or name.split(".")[-1] == cur.split(".")[-1].split("$")[-1] and (len(words) == 1 or words[-2] in ("public", "protected"))
                res[(cur, "<init>" if is_ctor else nm, md.group(1))] = "abstract" in words
                pend = None
    return res


def split_members(text):
    """클래스 본문(깊이 1)의 멤버를 (시작줄, 끝줄, 머리 글자열) 로 나눈다. 첫 타입 선언 하나만 본다."""
    clean = strip_noncode(text)
    n = len(clean)
    # 바깥 타입의 첫 '{'
    m = re.search(r"\b(?:class|interface|enum|@interface|record)\s+\w+[^{;]*\{", clean)
    if not m:
        return []
    i = m.end()
    out = []
    depth = 1
    start = i
    head_start = i
    while i < n and depth > 0:
        c = clean[i]
        if c == "{":
            if depth == 1:
                head = clean[head_start:i]
                # 본문 끝까지
                d = 1
                j = i + 1
                while j < n and d > 0:
                    if clean[j] == "{":
                        d += 1
                    elif clean[j] == "}":
                        d -= 1
                    j += 1
                out.append((head_start, j, head))
                i = j
                head_start = i
                continue
            depth += 1
        elif c == "}":
            depth -= 1
        elif c == ";" and depth == 1:
            out.append((head_start, i + 1, clean[head_start:i]))
            head_start = i + 1
        i += 1
    return out


def param_types(head):
    """머리에서 (이름, [단순 타입...]) 을 뽑는다. 메서드가 아니면 None."""
    h = re.sub(r"@\w+(?:\.\w+)*(?:\s*\([^)]*\))?", " ", head)
    k = h.find("(")
    if k < 0:
        return None
    before = h[:k].strip().split()
    if not before:
        return None
    name = before[-1]
    if not re.match(r"^[A-Za-z_]\w*$", name):
        return None
    d = 0
    e = None
    for j in range(k, len(h)):
        if h[j] == "(":
            d += 1
        elif h[j] == ")":
            d -= 1
            if d == 0:
                e = j
                break
    if e is None:
        return None
    inner = h[k + 1:e]
    parts = []
    dd = 0
    cur = ""
    for ch in inner:
        if ch in "<(":
            dd += 1
        elif ch in ">)":
            dd -= 1
        if ch == "," and dd == 0:
            parts.append(cur)
            cur = ""
        else:
            cur += ch
    if cur.strip():
        parts.append(cur)
    types = []
    for p in parts:
        p = re.sub(r"\bfinal\b", " ", p).strip()
        p = re.sub(r"<[^<>]*(?:<[^<>]*>[^<>]*)*>", "", p)
        varargs = "..." in p
        p = p.replace("...", "[]")
        toks = p.split()
        t = "".join(toks[:-1]) if len(toks) > 1 else p
        t = t.split(".")[-1] if "[" not in t else t.split(".")[-1]
        types.append(t)
    return name, types


def desc_types(desc):
    """서술자에서 단순 타입 목록."""
    a = desc[1:desc.index(")")]
    out = []
    i = 0
    prim = {"Z": "boolean", "B": "byte", "C": "char", "S": "short", "I": "int", "J": "long", "F": "float", "D": "double"}
    while i < len(a):
        dims = 0
        while a[i] == "[":
            dims += 1
            i += 1
        if a[i] == "L":
            j = a.index(";", i)
            t = a[i + 1:j].split("/")[-1].split("$")[-1]
            i = j + 1
        else:
            t = prim[a[i]]
            i += 1
        out.append(t + "[]" * dims)
    return out


def type_match(src_t, desc_t):
    if src_t == desc_t:
        return True
    base = src_t.rstrip("[]")
    dims_s = src_t.count("[]")
    if dims_s != desc_t.count("[]"):
        return False
    # 타입 변수(T, E, ...)는 지움 규칙으로 바뀌므로 짧은 대문자 이름이면 통과
    return bool(re.match(r"^[A-Z][A-Z0-9]?$", base)) or src_t.split("$")[-1] == desc_t.split("$")[-1]


def cmd_members(gap, jar, srcdir, out, listfile, only):
    want = {}
    for line in open(gap, encoding="utf-8"):
        p = line.rstrip("\n").split("\t")
        if p[0] == "MEMBER" and "$" not in p[1] and (not only or p[1] in only):
            want.setdefault(p[1], []).append((p[2], p[3]))
    flags = javap_flags(jar, want.keys())
    done = []
    skipped = []
    counter = 0
    for cls, ms in sorted(want.items()):
        rel = cls.replace(".", "/") + ".java"
        dp = os.path.join(out, rel)
        sp = os.path.join(srcdir, rel)
        if not os.path.exists(dp) or not os.path.exists(sp):
            continue
        ptext = open(sp, encoding="utf-8").read()
        ctext = open(dp, encoding="utf-8").read()
        pmembers = split_members(ptext)
        plines_starts = None
        chosen = []
        for name, desc in ms:
            ab = flags.get((cls, name, desc))
            if ab is None or ab:
                continue
            dts = desc_types(desc)
            cand = []
            for (s0, s1, head) in pmembers:
                pt = param_types(head)
                if pt is None:
                    continue
                nm, types = pt
                if name == "<init>":
                    if nm != cls.split(".")[-1]:
                        continue
                elif nm != name:
                    continue
                if len(types) != len(dts):
                    continue
                if all(type_match(a, b) for a, b in zip(types, dts)):
                    cand.append((s0, s1))
            if len(cand) != 1:
                skipped.append((cls, name, desc, len(cand)))
                continue
            chosen.append(cand[0])
        if not chosen:
            continue
        # 머리 주석(Javadoc)까지 포함해 소스 조각을 만든다: 직전 멤버 끝(head_start)부터 시작하므로 이미 포함된다
        blocks = []
        for (s0, s1) in sorted(set(chosen)):
            frag = ptext[s0:s1].strip("\n")
            counter += 1
            blocks.append(("m%d" % counter, frag))
        have = set(m.group(2).split(".")[-1] for m in IMPORT.finditer(ctext) if not m.group(3))
        have_full = set(m.group(0) for m in IMPORT.finditer(ctext))
        add = []
        for m in IMPORT.finditer(ptext):
            simple = m.group(2).split(".")[-1]
            if m.group(0) in have_full or (not m.group(3) and simple in have):
                continue
            add.append(m.group(0))
        idx = ctext.rstrip().rfind("}")
        body = ""
        for n, frag in blocks:
            body += "\n    // api-copy:begin " + n + "\n" + frag + "\n    // api-copy:end " + n + "\n"
        new = ctext[:idx] + body + ctext[idx:]
        if add:
            m = re.search(r"^package [^;]+;\n", new, re.M)
            new = new[:m.end()] + "\n" + "\n".join(x + " // api-copy:import" for x in add) + new[m.end():]
        open(dp, "w", encoding="utf-8").write(new)
        for n, _ in blocks:
            done.append(cls + "$" + n)
    if listfile:
        open(listfile, "w").write("\n".join(done) + "\n")
        open(listfile + ".skipped", "w").write("\n".join("\t".join(map(str, x)) for x in skipped) + "\n")
    print("끼워 넣음", len(done), "못 찾음/겹침", len(skipped))


def _files_of(listfile):
    return sorted(set(l.strip().split("$")[0].replace(".", "/") + ".java" for l in open(listfile) if l.strip()))


def cmd_nested_prune(log, out, listfile):
    errs = {}
    for line in open(log, encoding="utf-8", errors="replace"):
        m = re.match(r"^(/\S+?\.java):(\d+)(?::\d+)?:? (?:error|오류)", line)
        if m:
            i = m.group(1).find("src/main/java/")
            if i >= 0:
                errs.setdefault(m.group(1)[i + 14:], []).append(int(m.group(2)))
    removed = 0
    for rel in _files_of(listfile):
        if rel not in errs:
            continue
        path = os.path.join(out, rel)
        lines = open(path, encoding="utf-8").read().split("\n")
        for ln in sorted(set(errs[rel]), reverse=True):
            if ln - 1 >= len(lines):
                continue
            if "// api-copy:import" in lines[ln - 1]:
                lines[ln - 1] = None
                removed += 1
                continue
            b = None
            for k in range(ln - 1, -1, -1):
                mm = re.match(r"\s*// api-copy:(begin|end) (\S+)", lines[k] or "")
                if mm:
                    if mm.group(1) == "begin":
                        b = (k, mm.group(2))
                    break
            if b:
                k, name = b
                e = next((x for x in range(k, len(lines)) if lines[x].strip() == "// api-copy:end " + name), None)
                if e is not None:
                    del lines[k:e + 1]
                    removed += 1
        open(path, "w", encoding="utf-8").write("\n".join(l for l in lines if l is not None))
    print("걷어냄", removed)


def cmd_nested_finish(out, listfile):
    for rel in _files_of(listfile):
        path = os.path.join(out, rel)
        t = open(path, encoding="utf-8").read()
        t = re.sub(r"\n[ ]*// api-copy:(?:begin|end) \S+", "", t)
        t = t.replace(" // api-copy:import", "")
        open(path, "w", encoding="utf-8").write(t)
    print("표지 제거")


if __name__ == "__main__":
    a = sys.argv[1:]
    if a[0] == "classes":
        lf = a[a.index("--list") + 1] if "--list" in a else None
        cmd_classes(a[1], a[2], a[3], lf)
    elif a[0] == "nested":
        lf = a[a.index("--list") + 1] if "--list" in a else None
        cmd_nested(a[1], a[2], a[3], lf)
    elif a[0] == "members":
        lf = a[a.index("--list") + 1] if "--list" in a else None
        only = set(a[a.index("--only") + 1].split(",")) if "--only" in a else None
        cmd_members(a[1], a[2], a[3], a[4], lf, only)
    elif a[0] == "nested-prune":
        cmd_nested_prune(a[1], a[2], a[3])
    elif a[0] == "nested-finish":
        cmd_nested_finish(a[1], a[2])
    elif a[0] == "prune":
        cmd_prune(a[1], a[2], a[3])
    else:
        sys.exit(__doc__)
