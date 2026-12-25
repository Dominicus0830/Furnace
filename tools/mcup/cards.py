"""작업 카드: 장부의 남은 일을 스레드 하나가 읽고 바로 고칠 수 있는 글로 만든다.

  mcup.py cards 1.21.3 [--out 폴더] [--area entity] [--only Zombie]

카드마다 ① 바닐라 옛 본문 위에 새 판의 달라진 줄(-·+)을 겹쳐 보여 주고 ② 지금 Furnace 코드를 파일·줄과 함께 붙이고
③ 다 고친 뒤 칠 `done` 명령을 적는다. 옛 본문이 통째로 있으므로 Furnace 가 옛 본문과 다른 곳도 견줄 수 있다.
같은 고침이 세 번 이상 나오면 묶음 카드 하나로 모은다.

**카드에는 바닐라 이름과 디컴파일한 코드가 들어 있다. 커밋하거나 공유 폴더에 두지 않는다**(저장소·/mnt/project-files 아래로는 쓰지 않는다).
바닐라 본문은 Vineflower(Apache-2.0)로 푼다. jar 는 처음 한 번 Maven Central 에서 받아 캐시에 두고 sha256 을 확인한다.
"""
import collections
import difflib
import hashlib
import os
import re
import shutil
import subprocess
import sys
import urllib.request

import ledger
import packs
import mcup

DECOMPILER = "1.11.1"
OPTIONS = ("--variable-renaming=jad", "--log-level=error")
DECOMPILER_SHA256 = "a615d07ddbbcd489369674f40e42df639c32be95410890b38f173d5c1e2ea39c"
MIRRORS = ("https://repo.maven.apache.org/maven2", "https://maven-central.storage-download.googleapis.com/maven2")
CARD_SIZE = 40_000            # 한 파일의 글자 수가 이보다 커지면 다음 파일로 나눈다(메서드 하나는 쪼개지 않는다)
BUNDLE_MIN = 3                # 같은 고침이 이만큼 나오면 묶는다
BUNDLE_EXAMPLES = 2
LONG_BODY = 300               # 이보다 긴 본문은 달라진 곳 앞뒤만 보인다
LONG_DIFF = 500               # 그래도 이보다 길면 잘라 낸다(블록 표 초기화 같은 것)
LONG_FURNACE = 200
MARK = ".mcup-cards"
NAMED = re.compile(r"(m:|d:|c:|f\d+:|t\d+:)")
SHARED = "/mnt/project-files"


# ───────────────────────── 바닐라 본문 풀기 ─────────────────────────

def decompiler_jar():
    given = os.environ.get("FURNACE_DECOMPILER")
    if given:
        return given
    path = os.path.join(mcup.CACHE, "tools", f"vineflower-{DECOMPILER}.jar")
    if os.path.isfile(path):
        return path
    errors = []
    for mirror in MIRRORS:
        try:
            with urllib.request.urlopen(f"{mirror}/org/vineflower/vineflower/{DECOMPILER}/vineflower-{DECOMPILER}.jar", timeout=120) as r:
                data = r.read()
        except OSError as e:
            errors.append(f"{mirror}: {e}")
            continue
        if hashlib.sha256(data).hexdigest() != DECOMPILER_SHA256:
            errors.append(f"{mirror}: sha256 이 다르다")
            continue
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path + ".part", "wb") as f:
            f.write(data)
        os.replace(path + ".part", path)
        return path
    sys.exit("디컴파일러를 못 받았다(FURNACE_DECOMPILER 로 jar 를 직접 줄 수 있다)\n" + "\n".join(errors))


def decompiled(version):
    """그 판의 서버 jar 를 푼 폴더. jar 가 그대로면 다시 풀지 않는다."""
    work = os.path.join(mcup.CACHE, version, "work")
    jar = next((p for p in (os.path.join(work, n) for n in ("server-mojmap.jar", "server-inner.jar")) if os.path.isfile(p)), None)
    if jar is None:
        sys.exit(f"{version} 의 서버 jar 가 없다 — ./gradlew -PskipOracle=true :vanilla-extract:run -Pmc={version} -Pmode=sig-table")
    out = os.path.join(mcup.CACHE, version, "decompiled")
    stamp = f"{DECOMPILER} {' '.join(OPTIONS)} {os.path.getsize(jar)} {os.stat(jar).st_mtime_ns}\n"
    done = os.path.join(out, ".stamp")
    if os.path.isfile(done):
        with open(done, encoding="utf-8") as f:
            if f.read() == stamp:
                return out
    tool = decompiler_jar()
    shutil.rmtree(out, ignore_errors=True)
    java = os.path.join(os.environ["JAVA_HOME"], "bin", "java") if os.environ.get("JAVA_HOME") else "java"
    print(f"{version}: 바닐라 본문을 푸는 중(1분쯤)", file=sys.stderr)
    subprocess.run([java, "-jar", tool, *OPTIONS, jar, out], check=True)
    with open(done, "w", encoding="utf-8") as f:
        f.write(stamp)
    return out


# ───────────────────────── 자바 소스에서 메서드 찾기 ─────────────────────────

# path = 감싸는 클래스 이름들(가장 바깥은 뺌, 익명은 감싼 이름 있는 클래스 안에서의 번호), start·end 는 1부터 세는 줄 번호
Member = collections.namedtuple("Member", "path name params start end")
ANNOTATION = re.compile(r"@(?!interface\b)[\w.]+(\s*\((?:[^()]|\((?:[^()]|\([^()]*\))*\))*\))?")
CLASS = re.compile(r"\b(class|interface|enum|record)\s+([\w$]+)")
CREATION = re.compile(r"\bnew\s+[\w$.]+\s*(?:<[^()]*>)?\s*\(")


def closing(text, at):
    """at 의 '(' 와 짝인 ')' 자리(없으면 -1)."""
    depth = 0
    for i in range(at, len(text)):
        depth += text[i] == "(" and 1 or text[i] == ")" and -1 or 0
        if not depth:
            return i
    return -1


def anonymous(head):
    """'… new T(…)' 로 끝나는 머리인가(뒤의 '{' 는 익명 클래스 몸통)."""
    return head.endswith(")") and any(closing(head, m.end() - 1) == len(head) - 1 for m in CREATION.finditer(head))


def parameter_types(text):
    """'final List<T> a, int... b' → ('List', 'int[]')"""
    parts, depth, last = [], 0, 0
    for i, c in enumerate(text):
        depth += c in "<([" and 1 or c in ">)]" and -1 or 0
        if c == "," and not depth:
            parts.append(text[last:i])
            last = i + 1
    parts.append(text[last:])
    out = []
    for part in parts:
        while "<" in part:
            part, n = re.subn(r"<[^<>]*>", "", part)
            if not n:
                break
        words = part.replace("...", "[] ").replace(" []", "[]").split()
        words = [w for w in words if w != "final"]
        if len(words) > 1:
            kind = "".join(words[:-1]) + ("[]" if words[-1].endswith("[]") else "")
            out.append(kind.rsplit(".", 1)[-1])
    return tuple(out)


def parse_java(text):
    """메서드·생성자(<init>)·정적 초기화(<clinit>: static 블록과 static 필드)의 줄 범위. 컴파일러가 아니라 괄호만 센다."""
    members, scopes = [], []                       # scope = [종류, 이름, members 번호]; 종류 c 클래스 e 열거 a 익명 m 메서드 b 블록 p 괄호 안 f 배열 값
    counts = collections.Counter()                 # 이름 있는 클래스마다 익명 클래스 번호(javac 처럼 나온 순서)
    records, implicit = set(), set()
    head, last, mark = "", 0, 0
    starts = [0] + [m.end() for m in re.finditer("\n", text)]

    def line(at):
        low, high = 0, len(starts)
        while high - low > 1:
            middle = (low + high) // 2
            low, high = (middle, high) if starts[middle] <= at else (low, middle)
        return low + 1

    def first(at):                                 # 앞 문장 뒤의 첫 글자(주석 포함)
        return line(at + len(text[at:]) - len(text[at:].lstrip()))

    def path():
        return tuple(n for k, n, _ in scopes if k in "cea")[1:]

    def owner():
        return next((n for k, n, _ in reversed(scopes) if k in "cea"), "")

    def frozen():                                  # 괄호 안 람다·배열 값 속인가(그 안의 익명 클래스는 다시 클래스로 읽는다)
        return next((k in "pf" for k, _, _ in reversed(scopes) if k in "pfceam"), False)

    def open_anonymous(saved):
        named = tuple(n for k, n, _ in scopes if k in "ce")
        counts[named] += 1
        scopes.append(["a", str(counts[named]), saved])

    for m in ledger.SCAN.finditer(text):
        token = m[0]
        head, last = head + text[last:m.start()], m.end()
        nearest = scopes[-1][0] if scopes else ""
        in_class = nearest in ("c", "e", "a")
        if token[0] in "\"'":
            head += '""'
        elif token[0] == "/":
            head += " "
        elif token == "{":
            clean = " ".join(ANNOTATION.sub(" ", head).split())
            kind = CLASS.search(clean)
            call = re.search(r"([\w$]+)\s*\(", clean)
            if anonymous(clean):
                open_anonymous((head, mark))
            elif clean.count("(") > clean.count(")"):
                scopes.append(["p", "", None])
                head += token
                continue
            elif kind and "=" not in clean[:kind.start()] and "(" not in clean[:kind.start()]:
                scopes.append(["e" if kind[1] == "enum" else "c", kind[2], None])
                if kind[1] == "record":                                               # 소스에 없는 표준 생성자
                    records.add(path())
                    opened = clean.find("(", kind.end())
                    implicit.add(len(members))
                    members.append(Member(path(), "<init>", parameter_types(clean[opened + 1:closing(clean, opened)]), first(mark), line(m.start())))
            elif in_class and clean.endswith("static"):
                scopes.append(["m", "<clinit>", len(members)])
                members.append(Member(path(), "<clinit>", (), first(mark), 0))
            elif in_class and call and "=" not in clean[:call.start()] and not (nearest == "e" and clean.startswith(call[1])):
                name = "<init>" if call[1] == owner() else call[1]
                end = closing(clean, call.end() - 1)
                scopes.append(["m", name, len(members)])
                members.append(Member(path(), name, parameter_types(clean[call.end():end]), first(mark), 0))
            elif in_class and clean.split()[-1:] == [owner()]:
                scopes.append(["m", "<init>", len(members)])                      # 레코드의 줄인 생성자
                members.append(Member(path(), "<init>", None, first(mark), 0))
            elif nearest == "e" and re.fullmatch(r"(.*,\s*)?[A-Z_0-9$]+(\s*\(.*\))?", clean):
                open_anonymous((head, mark))                                      # 열거 상수의 몸통
            elif in_class and "=" in clean:
                scopes.append(["f", "", None])
                head += token
                continue
            else:
                scopes.append(["b", "", None])
            head, mark = "", m.end()
        elif token == "}":
            if not scopes:
                continue
            kind, _, index = scopes.pop()
            if kind == "m":
                members[index] = members[index]._replace(end=line(m.start()))
            if kind == "a":                                                       # 익명 클래스 앞의 문장을 이어 간다
                head, mark = index[0] + "{}", index[1]
                continue
            if kind in "pf" or frozen():
                head += token
                continue
            head, mark = "", m.end()
        elif token == ";":
            if frozen():
                head += token
                continue
            if in_class:
                clean = " ".join(ANNOTATION.sub(" ", head).split())
                before = clean.split("=")[0]
                if re.search(r"\bstatic\b", before) and ("(" not in before):
                    members.append(Member(path(), "<clinit>", (), first(mark), line(m.start())))
                elif nearest == "e" and re.match(r"[A-Z_0-9$]+\b", clean) and not re.match(r"[A-Z_0-9$]+\s+\w", clean):
                    members.append(Member(path(), "<clinit>", (), first(mark), line(m.start())))
                elif "=" not in clean:
                    call = re.search(r"([\w$]+)\s*\((.*)\)", clean)
                    if call:                                                      # 몸통 없는 메서드
                        members.append(Member(path(), call[1], parameter_types(call[2]), first(mark), line(m.start())))
                    elif path() in records and clean:                             # 레코드의 필드 = 접근자(소스에 안 나온다)
                        members.append(Member(path(), clean.split()[-1], (), first(mark), line(m.start())))
            head, mark = "", m.end()
    written = {(x.path, len(x.params)) for i, x in enumerate(members) if x.name == "<init>" and x.params is not None and i not in implicit}
    return [x for i, x in enumerate(members) if x.end and not (i in implicit and (x.path, len(x.params)) in written)]


def descriptor_types(desc):
    """'(Lx/Foo$Bar;[I)V' → ('Bar', 'int[]')"""
    primitive = dict(zip("BCDFIJSZ", "byte char double float int long short boolean".split()))
    out = []
    for arrays, one in re.findall(r"(\[*)(L[^;]+;|[BCDFIJSZ])", desc[1:desc.index(")")]):
        name = primitive.get(one) or re.split(r"[/$]", one[1:-1])[-1]
        out.append(name + "[]" * len(arrays))
    return tuple(out)


def pick(members, parts, name, desc):
    """그 바닐라 메서드(또는 Furnace 이름)에 맞는 소스 구간들. desc 가 None 이면 같은 이름을 모두."""
    parts = tuple(p if p.isdigit() else p.lstrip("0123456789") for p in parts)
    named = [x for x in members if x.name == name]
    found = [x for x in named if x.path == parts] or [x for x in named if parts and x.path[-len(parts):] == parts] or ([] if parts else named)
    if not found and any(p.isdigit() for p in parts):                         # 번호가 어긋나면 아무 익명 클래스
        unnumbered = lambda path: tuple("#" if p.isdigit() else p for p in path)
        want_path = unnumbered(parts)
        found = [x for x in named if unnumbered(x.path)[-len(want_path):] == want_path]
    if desc is None or name == "<clinit>" or not found:
        return found
    want = descriptor_types(desc)
    for skip in (0, 1, 2) if name == "<init>" else (0,):                      # 안쪽·열거 클래스 생성자는 소스에 없는 인자가 앞에 붙는다
        same = [x for x in found if x.params is not None and len(x.params) == len(want) - skip]
        if same:
            score = max(sum(a == b for a, b in zip(x.params, want[skip:])) for x in same)
            return [x for x in same if sum(a == b for a, b in zip(x.params, want[skip:])) == score][:2]
    return found if len(found) == 1 else []


class Sources:
    """자바 파일을 한 번만 읽고 나눈다."""

    def __init__(self):
        self.files = {}

    def read(self, path):
        if path not in self.files:
            if os.path.isfile(path):
                with open(path, encoding="utf-8") as f:
                    text = f.read()
                self.files[path] = (text.split("\n"), parse_java(text))
            else:
                self.files[path] = None
        return self.files[path]


def dedent(lines):
    width = min((len(x) - len(x.lstrip()) for x in lines if x.strip()), default=0)
    return [x[width:] for x in lines]


def vanilla_body(sources, root, unit):
    """디컴파일한 본문 줄들. 못 찾으면 None."""
    owner, name, desc = unit
    top, *parts = owner.split("$")
    read = sources.read(os.path.join(root, top + ".java"))
    if read is None:
        return None
    lines, members = read
    out = []
    for x in pick(members, parts, name, desc):
        out += ([""] if out and name != "<clinit>" else []) + dedent(lines[x.start - 1:x.end])
    return out or None


def mentioned(lines, members, owner, method):
    """클래스까지만 적힌 위치: 바닐라 이름(클래스, 아이템·블록 식 이름, 메서드)이 나오는 줄과 그 줄을 가장 많이 품은 메서드들."""
    names = [p for p in mcup.short(owner).split("$") if not p.isdigit()]
    terms = {re.escape(n) for n in names}
    for n in names:
        stem = re.sub(r"(?<=[a-z])(Item|Block|Entity|Feature)$", "", n)
        snake = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", stem).lower()
        if "_" in snake:
            terms |= {snake, snake.upper()}
    if not method.startswith("<") and re.search(r"[a-z][A-Z]", method):
        terms.add(rf"\b{re.escape(method)}\b")
    pattern = re.compile("|".join(sorted(terms, key=len, reverse=True)))
    hits = [i for i, x in enumerate(lines, 1) if pattern.search(x) and not x.startswith("import ")]
    held = collections.Counter()
    for at in hits:
        around = [m for m in members if m.start <= at <= m.end]
        if around:
            held[min(around, key=lambda m: m.end - m.start)] += 3 if method in lines[at - 1] else 1
    return hits, [m for m, _ in held.most_common(2)]


def diff_lines(old, new):
    """옛 본문 전체에 새 판의 달라진 줄을 겹친다. 지역 변수 번호만 다른 줄은 '~' 다."""
    plain = lambda xs: [re.sub(r"\b([a-z]+)\d+\b|(\$\$)\d+", lambda m: m[1] or m[2], x.strip()) for x in xs]
    out = []
    for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, plain(old), plain(new), autojunk=False).get_opcodes():
        if tag == "equal":
            out += [" " + a if a.strip() == b.strip() else "~" + b for a, b in zip(old[i1:i2], new[j1:j2])]
        else:
            out += ["-" + x for x in old[i1:i2]] + ["+" + x for x in new[j1:j2]]
    if len(out) > LONG_BODY:                                                  # 긴 본문은 달라진 곳 앞뒤 8줄만
        keep = set()
        for i, x in enumerate(out):
            if x[:1] in "-+~":
                keep.update(range(i - 8, i + 9))
        short, gap = [], False
        for i, x in enumerate(out):
            if i in keep or i < 3:
                short.append(x)
                gap = False
            elif not gap:
                short.append(" … (그대로인 줄은 줄임 — 디컴파일 원문에서 본다)")
                gap = True
        out = short
    if len(out) > LONG_DIFF:
        out = out[:LONG_DIFF] + [f" … (뒤 {len(out) - LONG_DIFF}줄은 줄임 — 디컴파일 원문 두 판을 견준다)"]
    return out


def token_diff(old, new):
    """소스에서 못 찾았을 때: 명령 토큰의 차이."""
    return [x for x in difflib.unified_diff((old or "").split(), (new or "").split(), lineterm="", n=4) if not x.startswith(("---", "+++"))][:200]


def constants(lines):
    """본문의 수·글자 상수. 0·1 처럼 어디에나 있는 것은 뺀다."""
    out = []
    for text in lines:
        for one in re.findall(r'"(?:\\.|[^"\\])*"|(?<![\w.])\d+(?:\.\d+)?(?:E-?\d+)?', text):
            if one not in ("0", "1", "2", "0.0", "1.0") and one != '""' and one not in out:
                out.append(one)
    return out


def missing_constants(vanilla, furnace):
    have = " ".join(furnace).replace("_", "")
    numbers = set()
    for one in re.findall(r"(?<![\w.])(0x[0-9a-fA-F]+|\d+(?:\.\d+)?(?:[eE]-?\d+)?)", have):
        numbers.add(float(int(one, 16)) if one.startswith("0x") else float(one))
    return [c for c in constants(vanilla) if (c[1:-1] not in have if c[0] == '"' else float(c) not in numbers)]


# ───────────────────────── 같은 고침 ─────────────────────────

def signature(old, new):
    """두 본문의 명령 차이 중 이름·상수가 든 것: {(빠진 것, 더해진 것)}."""
    x, y = old.split(), new.split()
    if len(x) * len(y) > 4_000_000:
        return frozenset()
    out = set()
    for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, x, y, autojunk=False).get_opcodes():
        if tag != "equal":
            hunk = tuple(tuple(t for t in side if NAMED.match(t)) for side in (x[i1:i2], y[j1:j2]))
            if any(hunk):
                out.add(hunk)
    return frozenset(out)


def readable(tokens):
    return " ".join(re.sub(r"^(m:|d:|c:|f\d+:|t\d+:)", "", t) for t in tokens) or "(없음)"


# ───────────────────────── 카드 ─────────────────────────

class Cards:
    def __init__(self, work, old_root, new_root):
        self.work, self.old_root, self.new_root = work, old_root, new_root
        self.sources = Sources()
        self.class_places = collections.defaultdict(collections.Counter)       # 새 판 클래스 → 그 클래스의 것이 옮겨진 Furnace 클래스
        for owner, units in work.a.units.items():
            after = work.diff.classes.get(owner, owner)
            for unit in [()] + list(units):
                row = work.ledger.rows.get(work.a.key(owner, *unit))
                if row and row.state == "옮김":
                    self.class_places[after].update(p.split("#")[0] for p in row.where.split(","))

    def name(self, change):
        """done 명령에 쓰는 이름."""
        side, unit = (self.work.b, change.new) if change.new else (self.work.a, change.old)
        owner, method, desc = unit
        short = mcup.short(owner)
        return f"{owner if short in side.shared else short}.{method}{mcup.plain_desc(desc)}"

    def command(self, changes, row):
        target = self.work.b.name
        names = " ".join(f"'{self.name(c)}'" for c in changes)
        head = f"python3 tools/mcup/mcup.py done {names} --mc {target}"
        if changes[0].kind == "사라짐":
            return head + " --gone"
        own = all(c.old and self.work.ledger.rows.get(self.work.a.key(*c.old)) for c in changes)
        if row and own:
            return head
        if row:                                                                # 클래스 줄만 있거나 새 메서드
            flag = {"옮김": "--at", "표": "--table", "해당없음": "--na", "빠짐": "--missing"}[row.state]
            return f"{head} {flag} '{row.where}'"
        return head + " --at <옮긴 Furnace 위치>   # 옮기지 않으면 --na '<까닭>' 이나 --missing '<번호 설명>'"

    def furnace(self, where, unit=None):
        """(제목, 줄들) 목록. unit 을 주면 클래스까지만 적힌 위치에서 그 바닐라 이름이 나오는 곳을 더 붙인다."""
        out = []
        for place in where.split(","):
            owner, _, method = place.partition("#")
            top, *parts = owner.split("$")
            relative = os.path.relpath(os.path.join(ledger.SRC, (ledger.ROOT + top).replace(".", "/") + ".java"), mcup.REPO)
            read = self.sources.read(os.path.join(mcup.REPO, relative))
            if read is None:
                out.append((f"`{place}` — 파일이 없다: {relative}", []))
                continue
            lines, members = read
            found = pick(members, parts, method, None) if method else []
            if not found:
                note = "그 이름을 못 찾았다" if method else "클래스 단위"
                title = f"`{place}` — {note}: {relative} ({len(lines)}줄)"
                hits, near = mentioned(lines, members, unit[0], unit[1]) if unit else ([], [])
                if hits:
                    title += f". 바닐라 이름이 나오는 줄: {', '.join(map(str, hits[:12]))}{' …' if len(hits) > 12 else ''}"
                elif unit:
                    title += ". 파일 안에 바닐라 이름이 나오지 않으니 파일을 읽어 찾는다"
                out.append((title, []))
                for m in near:
                    body = dedent(lines[m.start - 1:m.end])
                    if len(body) > 80:
                        body = body[:80] + [f"… (전체는 {relative}:{m.start}-{m.end})"]
                    out.append((f"`{place}` 안의 가까운 곳(이름으로 찾은 것) — {relative}:{m.start}-{m.end}", body))
                continue
            if method == "<clinit>":
                body = [x for m in found for x in lines[m.start - 1:m.end]]
                out.append((f"`{place}` — {relative}:{found[0].start}", dedent(body)[:LONG_FURNACE]))
                continue
            for m in found:
                body = dedent(lines[m.start - 1:m.end])
                if len(body) > LONG_FURNACE:
                    body = body[:LONG_FURNACE] + [f"… (전체는 {relative}:{m.start}-{m.end})"]
                out.append((f"`{place}` — {relative}:{m.start}-{m.end}", body))
        return out

    def section(self, number, change, shown, with_furnace=True):
        """메서드 하나의 글. shown 은 같은 파일에서 이미 붙인 Furnace 코드의 제목 → 번호."""
        work, row = self.work, self.work.row(change)
        unit = change.new or change.old
        kind = {"본문": "본문 바뀜", "인자": "인자·반환형 바뀜", "사라짐": "사라짐", "새로": "새로 생김"}[change.kind]
        state = f"{row.state} ({row.basis})" if row else "장부에 없음"
        out = [f"## {number}. {kind} · `{self.name(change)}`", "", f"장부: {state}" + (f" · `{row.where}`" if row else "")]
        old = vanilla_body(self.sources, self.old_root, change.old) if change.old else None
        new = vanilla_body(self.sources, self.new_root, change.new) if change.new else None
        if change.old and old is None or change.new and new is None:
            a = work.a.coarse.get(change.old) if change.old else None
            b = work.b.coarse.get(change.new) if change.new else None
            out += ["", "디컴파일 원문에서 못 찾았다(컴파일러가 만드는 생성자·`switch` 표 따위일 수 있다). 명령 토큰의 차이:", "",
                    "```diff", *token_diff(a, b), "```"]
            for title, body in (("옛 본문", old), ("새 본문", new)):
                if body:
                    out += ["", title + ":", "", "```java", *body, "```"]
        elif old is not None and new is not None:
            lines = diff_lines(old, new)
            note = "" if any(x[:1] in "-+" for x in lines) else " — 글로는 차이가 안 보인다(타입·갈림길만 바뀌었을 수 있다)"
            out += ["", f"바닐라 {work.a.name} 본문에 {work.b.name} 의 차이를 겹친 것(`~` 는 지역 변수 번호만 바뀐 줄){note}:", "", "```diff", *lines, "```"]
        elif old is not None:
            out += ["", f"바닐라 {work.a.name} 본문({work.b.name} 에 없다):", "", "```java", *old[:LONG_BODY], "```"]
        else:
            out += ["", f"바닐라 {work.b.name} 본문:", "", "```java", *new[:LONG_BODY], "```"]
        if with_furnace and row and row.state == "옮김":
            code = []
            for title, body in self.furnace(row.where, unit):
                if not body:
                    out += ["", "Furnace " + title]
                elif title in shown:
                    out += ["", f"Furnace {title} — 위 {shown[title]}번에 붙인 것과 같다"]
                    code += body
                else:
                    shown[title] = number
                    out += ["", "지금 Furnace " + title, "", "```java", *body, "```"]
                    code += body
            absent = missing_constants(old, code) if old and code else []
            if absent:
                out += ["", "참고(기계가 본 것, 틀릴 수 있다): 옛 본문의 상수 가운데 위 Furnace 코드에 글자로 안 보이는 것 — " +
                        ", ".join(f"`{c}`" for c in absent[:12])]
        return "\n".join(out) + "\n"


def split(items, render, size=CARD_SIZE):
    """render(번호, item, shown) 를 차례로 붙여 size 를 넘으면 다음 장으로. → [(본문, items)]"""
    pages, text, held, shown = [], [], [], {}
    for item in items:
        part = render(len(held) + 1, item, shown)
        if held and sum(map(len, text)) + len(part) > size:
            pages.append(("\n".join(text), held))
            text, held, shown = [], [], {}
            part = render(1, item, shown)
        text.append(part)
        held.append(item)
    if held:
        pages.append(("\n".join(text), held))
    return pages


def order(change):
    unit = change.new or change.old
    return unit, change.kind


def build(work, old_root, new_root, only_area=None, only=None, only_pack=None):
    """→ [(파일 이름, 종류, 영역, 변경 목록, 글, Furnace 파일들)]. 모든 남은 일은 꼭 한 카드에 든다."""
    cards = Cards(work, old_root, new_root)
    target = work.b.name
    changes = sorted(work.todo, key=order)
    changes = [c for c in changes if (not only_area or ledger.area((c.new or c.old)[0]) == only_area)
               and (not only_pack or packs.pack((c.new or c.old)[0]) == only_pack)
               and (not only or mcup.short((c.new or c.old)[0]).split("$")[0] == only)]
    def home(c):
        """카드를 모으는 바깥 클래스: 옮겨진 클래스는 새 이름으로(옛 것과 새 것이 한 카드에 든다)."""
        top = (c.new or c.old)[0].split("$")[0]
        return top if c.new else work.diff.classes.get(top, top)

    same = collections.defaultdict(list)
    check, per_class = collections.defaultdict(list), collections.defaultdict(list)
    for c in changes:
        row = work.row(c)
        unit = c.new or c.old
        if row and row.state in ("표", "해당없음") and c.kind != "새로":
            check[ledger.area(unit[0])].append(c)
            continue
        key = signature(work.a.coarse.get(c.old, ""), work.b.coarse.get(c.new, "")) if c.kind in ("본문", "인자") else None
        if key:
            same[key].append(c)
        else:
            per_class[home(c)].append(c)
    out, used = [], set()

    def places(members):
        rows = [work.row(c) for c in members]
        owners = {p.split("#")[0].split("$")[0] for r in rows if r and r.state == "옮김" for p in r.where.split(",")}
        return sorted(owners)

    bundles = sorted((v for v in same.values() if len(v) >= BUNDLE_MIN), key=lambda v: (-len(v), order(v[0])))
    for key, v in same.items():
        if len(v) < BUNDLE_MIN:
            for c in v:
                per_class[home(c)].append(c)
    keys = {id(v): k for k, v in same.items()}
    for number, members in enumerate(bundles, 1):
        text = [f"# 묶음 B{number:03} — 같은 고침 {len(members)}곳 ({work.a.name} → {target})", "",
                "모두 명령 수준에서 같은 것이 바뀌었다. 보기의 고침을 정한 뒤 아래 목록에 똑같이 적용한다. 적용 전에 각 자리를 읽는다.", "",
                "| 빠진 것 | 더해진 것 |", "|---|---|"]
        text += [f"| `{readable(a)}` | `{readable(b)}` |" for a, b in sorted(keys[id(members)])]
        shown = {}
        text += ["", "\n".join(cards.section(i, c, shown) for i, c in enumerate(members[:BUNDLE_EXAMPLES], 1)), "## 모든 자리", ""]
        for c in members:
            row = work.row(c)
            where = []
            for title, _ in cards.furnace(row.where) if row and row.state == "옮김" else []:
                where.append(title)
            text += [f"- `{cards.name(c)}` — " + ("; ".join(where) if where else (f"{row.state}: {row.where}" if row else "장부에 없음")),
                     f"  - `{cards.command([c], row)}`"]
        out.append((f"bundle/B{number:03}.md", "묶음", "-", members, "\n".join(text) + "\n", places(members)))

    for top, members in sorted(per_class.items()):
        members.sort(key=order)
        area = ledger.area(top)
        ported = collections.Counter()
        for owner, found in cards.class_places.items():
            if owner.split("$")[0] == top:
                ported.update(found)

        def render(number, c, shown):
            row = work.row(c)
            return cards.section(number, c, shown) + f"\n적기: `{cards.command([c], row)}`\n"

        pages = split(members, render)
        name = mcup.short(top)
        if f"{area}/{name}".lower() in used:                                  # 이름이 같은 클래스(대소문자만 다른 것 포함)
            name += "-" + hashlib.sha256(top.encode()).hexdigest()[:4]
        used.add(f"{area}/{name}".lower())
        for index, (body, held) in enumerate(pages, 1):
            head = [f"# {mcup.short(top)} — {work.a.name} → {target}" + (f" ({index}/{len(pages)})" if len(pages) > 1 else ""), "",
                    f"바닐라 `{top}` · 영역 {area} · 이 장 {len(held)}개(클래스 전체 {len(members)}개)"]
            if ported:
                head.append("이 클래스의 것이 옮겨진 Furnace 클래스: " + ", ".join(f"`{p}` {n}" for p, n in ported.most_common(8)))
            out.append((f"{area}/{name}{f'-{index}' if len(pages) > 1 else ''}.md", "클래스", area, held,
                        "\n".join(head) + "\n\n" + body, places(held) or [p for p, _ in ported.most_common(3)]))

    for area, members in sorted(check.items()):
        def render(number, c, shown):
            return cards.section(number, c, shown, with_furnace=False) + f"\n적기: `{cards.command([c], work.row(c))}`\n"

        pages = split(members, render)
        for index, (body, held) in enumerate(pages, 1):
            head = [f"# 확인만 — {area} {index}/{len(pages)} ({work.a.name} → {target})", "",
                    "장부가 `표`(추출기가 다시 만듦)·`해당없음` 인 것이다. 표는 데이터를 다시 뽑았는지, 해당없음은 까닭이 새 본문에도 맞는지만 보고 적는다."]
            out.append((f"check/{area}-{index:02}.md", "확인", area, held, "\n".join(head) + "\n\n" + body, []))
    return out


def index_text(work, cards):
    total = sum(len(c[3]) for c in cards)
    kinds = collections.Counter(c[1] for c in cards)
    text = [f"# 작업 카드 {work.a.name} → {work.b.name}", "",
            "**바닐라 코드가 들어 있다. 커밋하거나 공유 폴더에 두지 않는다.**", "",
            f"남은 일 {total}개 · 카드 {len(cards)}장 ({', '.join(f'{k} {n}' for k, n in kinds.items())})", "",
            "순서: 묶음(여러 곳의 같은 고침) → 영역별 클래스 카드(영역끼리는 나란히) → 확인만. 같은 Furnace 파일이 든 카드는 한 스레드가 맡는다.", "",
            "| 카드 | 종류 | 영역 | 메서드 | 글자 | Furnace |", "|---|---|---|---|---|---|"]
    for name, kind, area, members, body, files in cards:
        text.append(f"| [{name}]({name}) | {kind} | {area} | {len(members)} | {len(body)} | {', '.join(files[:4])}{' …' if len(files) > 4 else ''} |")
    return "\n".join(text) + "\n"


def inside(path, parent):
    path, parent = os.path.realpath(path), os.path.realpath(parent)
    return path == parent or path.startswith(parent + os.sep)


def write(out, work, cards):
    if inside(out, mcup.REPO) or inside(out, SHARED):
        sys.exit("카드에는 바닐라 코드가 들어 있다 — 저장소나 공유 폴더 아래에는 만들지 않는다")
    if os.path.isdir(out) and os.listdir(out):
        if not os.path.isfile(os.path.join(out, MARK)):
            sys.exit(f"{out} 은 비어 있지 않고 카드 폴더도 아니다")
        shutil.rmtree(out)
    os.makedirs(out, exist_ok=True)
    open(os.path.join(out, MARK), "w").close()
    for name, _, _, _, body, _ in cards:
        path = os.path.join(out, name)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "w", encoding="utf-8") as f:
            f.write(body)
    with open(os.path.join(out, "index.md"), "w", encoding="utf-8") as f:
        f.write(index_text(work, cards))


def cmd_cards(o):
    work = ledger.Work(o.target)
    if work.diff is None:
        sys.exit("목표 판이 장부의 기준 판과 같다 — 다음 판을 준다")
    cards = build(work, decompiled(work.a.name), decompiled(work.b.name), o.area, o.only, o.pack)
    out = o.out or os.path.join(mcup.CACHE, "cards", f"{work.a.name}-{work.b.name}")
    write(out, work, cards)
    count = collections.Counter()
    for c in cards:
        count[c[1]] += 1
    lost = sum(c[4].count("디컴파일 원문에서 못 찾았다") for c in cards)
    print(f"{work.a.name} → {work.b.name}: 남은 일 {sum(len(c[3]) for c in cards)}개를 카드 {len(cards)}장에 담음 {dict(count)}")
    print(f"  원문에서 못 찾아 토큰으로 보인 것 {lost}개")
    print(f"  {out}/index.md  (바닐라 코드가 들어 있다 — 커밋·공유 금지)")


def add_commands(sub):
    c = sub.add_parser("cards"); c.add_argument("target"); c.add_argument("--out")
    c.add_argument("--area", choices=[n for n, _ in ledger.AREAS]); c.add_argument("--only", help="바닐라 클래스 짧은 이름 하나")
    c.add_argument("--pack", choices=packs.NAMES, help="작업 묶음 하나(packs.py)")
    c.set_defaults(run=cmd_cards)
