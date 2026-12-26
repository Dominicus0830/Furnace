"""이식 장부: 바닐라 메서드마다 "Furnace 의 어디가, 어떤 본문을 보고 옮긴 것인가"를 적고, 판이 바뀌면 남은 일을 센다.

장부는 tools/mcup/ledger/<영역>.tsv 다. 한 줄이 바닐라 메서드 하나(또는 클래스 하나)이고 칸은 다섯이다.
  열쇠     바닐라 클래스(패키지 뺌)·메서드·서술자의 SHA-256 앞 12자리. 이름은 적지 않는다(Mojang 이름을 더하지 않는 규칙)
  지문     그 줄을 적을 때 본 본문의 SHA-256 앞 12자리. 사라진 메서드를 처리했으면 '-'
  상태     옮김 · 표 · 해당없음 · 빠짐
  근거     이름 · 주석 · 모양(기계가 짚음) · 사람(읽고 적음)
  위치     옮김: Furnace 클래스#메서드(쉼표로 여럿, org.domi.furnace.server. 는 뺀다) / 표: vanilla-extract 도구 이름 / 해당없음: 이유 / 빠짐: 작업 번호와 설명
BASE 는 장부의 기준 판이다. 장부에 줄이 없는 메서드는 "그 판의 본문을 본 것"으로 치므로, 그 뒤로 본문이 바뀌면 할 일이 된다.
쓰는 법은 README.md.
"""
import collections
import glob
import gzip
import hashlib
import math
import os
import re
import sys

import mcup
import packs

DIR = os.path.join(mcup.HERE, "ledger")
SRC = os.path.join(mcup.REPO, "furnace-server", "src", "main", "java")
ROOT = "org.domi.furnace.server."
STATES = ("옮김", "표", "해당없음", "빠짐")
BASES = ("이름", "주석", "모양", "사람")
GONE = "-"
HEADER = "# 이식 장부 — 손으로 고치지 않는다. python3 tools/mcup/mcup.py done 으로 적는다(tools/mcup/README.md). 칸: 열쇠, 지문, 상태, 근거, 위치\n"
AREAS = (("block", r"world/level/(block|material|redstone)/"), ("entity", r"world/(entity|effect|damagesource|food|scores)/"),
         ("item", r"world/(item|inventory)/"), ("world", r"world/|server/level/"), ("command", r"commands/|server/commands/"),
         ("network", r"network/|server/(network|players|packs)/"), ("server", r""))
Row = collections.namedtuple("Row", "key print state basis where")


def digest(text):
    return hashlib.sha256(text.encode()).hexdigest()[:12]


def area(owner):
    path = owner.replace("net/minecraft/", "", 1)
    return next(name for name, pattern in AREAS if re.match(pattern, path))


# ───────────────────────── 바닐라 쪽 ─────────────────────────

class Version:
    """한 판의 장부 단위. 람다 본문은 그것을 만드는 메서드에 합친다(람다 번호는 판마다 흔들린다)."""

    def __init__(self, name):
        path = mcup.token_path(name)
        if not os.path.isfile(path):
            sys.exit(f"{name} 의 메서드 토큰이 없다 — mcup.py prepare {name}")
        raw = collections.defaultdict(dict)
        with gzip.open(path, "rt", encoding="utf-8") as f:
            for line in f:
                part = line.rstrip("\n").split("\t")
                if len(part) != 6:
                    sys.exit(f"{name} 의 메서드 토큰이 옛 형식이다 — mcup.py prepare {name}")
                if not mcup.SKIP.match(part[0]):
                    raw[part[0]][(part[1], part[2])] = (part[3], part[4], [x for x in part[5].split(",") if x])
        self.name = name
        self.units, self.words, self.coarse = {}, {}, {}
        for owner, methods in raw.items():
            lambdas = {n: v for (n, _), v in methods.items() if n.startswith("lambda$")}
            self.units[owner] = {}
            for (n, d), value in methods.items():
                if not n.startswith("lambda$") and not generated(owner, n, value[0]):
                    fine, coarse = [], []
                    self._fold(value, lambdas, set(), fine, coarse)
                    self.units[owner][(n, d)] = " { ".join(fine)
                    self.coarse[(owner, n, d)] = " { ".join(coarse)          # 카드의 "같은 고침" 묶음용
                    self.words[(owner, n, d)] = words(" ".join(coarse))
        names = collections.Counter(mcup.short(o) for o in self.units)
        self.shared = {n for n, count in names.items() if count > 1}

    def _fold(self, value, lambdas, seen, fine, coarse):
        coarse.append(value[0])
        fine.append(value[1])
        for name in value[2]:
            if name in lambdas and name not in seen:
                seen.add(name)
                self._fold(lambdas[name], lambdas, seen, fine, coarse)

    def key(self, owner, name="*", desc=""):
        base = owner if mcup.short(owner) in self.shared else mcup.short(owner)     # 짧은 이름이 겹칠 때만 패키지까지
        return digest(f"{base}.{name}{mcup.plain_desc(desc)}")

    def class_text(self, owner):
        return "\n".join(f"{n}{mcup.plain_desc(d)} {t}" for (n, d), t in sorted(self.units[owner].items()))


def generated(owner, name, tokens):
    """컴파일러가 만든 메서드. 상수·필드가 바뀌면 <clinit> 이나 생성자에서 드러나므로 따로 세지 않는다."""
    if name in ("values", "valueOf", "$values") or name.startswith("access$"):
        return True
    if name in ("toString", "hashCode", "equals"):
        return f" d:{name}:" in f" {tokens}"                             # 레코드
    fields = re.findall(r"f181:(\S+)", tokens)
    return name == "<init>" and mcup.short(owner).split("$")[-1].isdigit() and all(re.match(r"(this|val)\$", f) for f in fields)


def words(tokens):
    """비슷함을 재는 낱말: 부르는 이름·필드·형식·상수."""
    return {re.sub(r"^([a-z]+)\d*:", r"\1:", t) for t in tokens.split() if re.match(r"[mfcdt]\d*:", t)}


Change = collections.namedtuple("Change", "kind old new")       # kind = 본문·인자·사라짐·새로, old/new = (클래스, 메서드, 서술자) 또는 None


class Diff:
    """두 판에서 달라진 장부 단위와, 이름만 바뀐 것(moves: 옛 단위 → 새 단위)."""

    def __init__(self, a, b):
        self.a, self.b = a, b
        hop = mcup.Hop(mcup.vanilla(a.name), mcup.vanilla(b.name))
        self.classes = hop.classes
        names = {mcup.short(o): mcup.short(n) for o, n in hop.renamed.items()}
        pattern = re.compile(r"(?<![\w$])(%s)(?![\w$])" % "|".join(map(re.escape, sorted(names, key=len, reverse=True)))) if names else None

        def renamed(text):
            return pattern.sub(lambda m: names[m[1]], text) if pattern else text

        self.changes, self.moves = [], {}
        for owner, units in a.units.items():
            target = self.classes.get(owner)
            if target not in b.units:
                self.changes += [Change("사라짐", (owner, *k), None) for k in units]
                continue
            fresh = {(n, mcup.plain_desc(d)): (n, d) for n, d in b.units[target]}
            left = []
            for (n, d), text in units.items():
                other = fresh.pop((n, mcup.plain_desc(d, names)), None)
                if other is None:
                    left.append((n, d, renamed(text)))
                elif b.units[target][other] in (text, renamed(text)):
                    self.moves[(owner, n, d)] = (target, *other)
                else:
                    self.changes.append(Change("본문", (owner, n, d), (target, *other)))
            for n, d, text in left:
                same = [k for k, o in fresh.items() if b.units[target][o] == text and len(text.split()) > mcup.MIN_BODY]
                named = [k for k in fresh if k[0] == n]
                if len(same) == 1:
                    self.moves[(owner, n, d)] = (target, *fresh.pop(same[0]))
                elif named:
                    best = min(named, key=lambda k: (mcup.edit_size(text, b.units[target][fresh[k]]), k))
                    self.changes.append(Change("인자", (owner, n, d), (target, *fresh.pop(best))))
                else:
                    self.changes.append(Change("사라짐", (owner, n, d), None))
            self.changes += [Change("새로", None, (target, *o)) for o in fresh.values()]
        known = set(self.classes.values())
        for owner, units in b.units.items():
            if owner not in known:
                self.changes += [Change("새로", None, (owner, *k)) for k in units]


# ───────────────────────── 장부 파일 ─────────────────────────

class Ledger:
    def __init__(self):
        with open(os.path.join(DIR, "BASE"), encoding="utf-8") as f:
            self.base = f.read().strip()
        self.rows, self.areas, self.problems = {}, {}, []
        for path in sorted(glob.glob(os.path.join(DIR, "*.tsv"))):
            name = os.path.basename(path)[:-4]
            with open(path, encoding="utf-8") as f:
                for number, line in enumerate(f, 1):
                    if line.startswith("#") or not line.strip():
                        continue
                    row, problem = parse(line.rstrip("\n"))
                    if row and row.key in self.rows and self.rows[row.key] != row:
                        problem = f"같은 열쇠가 두 번 나온다({row.key}) — 병합하며 겹쳤다. mcup.py tidy 로 고친다"
                    if problem:
                        self.problems.append(f"{name}.tsv:{number}: {problem}")
                    if row:
                        self.rows.setdefault(row.key, row)
                        self.areas.setdefault(row.key, name)

    def put(self, row, name):
        self.rows[row.key], self.areas[row.key] = row, name

    def save(self):
        by_area = collections.defaultdict(list)
        for key, row in self.rows.items():
            by_area[self.areas[key]].append(row)
        for name, _ in AREAS:
            path = os.path.join(DIR, name + ".tsv")
            rows = sorted(by_area[name], key=lambda r: (STATES.index(r.state), r.where, r.key))
            with open(path, "w", encoding="utf-8") as f:
                f.write(HEADER + "".join("\t".join(r) + "\n" for r in rows))
        with open(os.path.join(DIR, "BASE"), "w", encoding="utf-8") as f:
            f.write(self.base + "\n")


VANILLA_NAME = re.compile(r"net[./]minecraft|com[./]mojang")


def parse(line):
    part = line.split("\t")
    if len(part) != 5:
        return None, "칸이 다섯이 아니다"
    row = Row(*part)
    if not re.fullmatch(r"[0-9a-f]{12}", row.key):
        return None, "열쇠가 12자리 해시가 아니다"
    if row.print != GONE and not re.fullmatch(r"[0-9a-f]{12}", row.print):
        return row, "지문이 12자리 해시가 아니다"
    if row.state not in STATES or row.basis not in BASES:
        return row, "모르는 상태나 근거"
    if not row.where.strip():
        return row, "위치(또는 이유)가 비었다"
    if VANILLA_NAME.search(line):
        return row, "Mojang 패키지 이름이 들어 있다 — 장부에는 Furnace 이름과 해시만 적는다"
    return row, None


# ───────────────────────── Furnace 쪽 ─────────────────────────

def ported():
    """@VanillaPort: 바닐라 클래스 → Furnace 클래스들(바깥 클래스 이름, '/' 구분)."""
    sys.path.insert(0, os.path.join(mcup.REPO, "tools", "vanilla-port"))
    port_map = __import__("vanilla-port-map")
    out = collections.defaultdict(list)
    for vanilla, furnace, _ in port_map.scan():
        out[vanilla.replace(".", "/")].append(furnace.replace(".", "/"))
    return out


def in_scope(owner, ports):
    return owner in ports or owner.split("$")[0] in ports


class Places:
    """장부의 위치가 아직 소스에 있는지 본다(빌드 없이 — 파일과 이름만)."""

    def __init__(self):
        self.text = {}

    def missing(self, row):
        if row.state != "옮김":
            return []
        return [p for p in row.where.split(",") if not self._exists(p)]

    def _exists(self, place):
        owner, _, method = place.partition("#")
        path = os.path.join(SRC, (ROOT + owner).split("$")[0].replace(".", "/") + ".java")
        if path not in self.text:
            self.text[path] = None
            if os.path.isfile(path):
                with open(path, encoding="utf-8") as f:
                    self.text[path] = f.read()
        text = self.text[path]
        names = [n for n in owner.split("$")[1:] if not n.isdigit()]
        if method and not method.startswith("<"):
            names.append(method)
        return text is not None and all(re.search(rf"\b{re.escape(n)}\b", text) for n in names)


# ───────────────────────── 자동으로 짚기 ─────────────────────────

SCAN = re.compile(r'//[^\n]*|/\*.*?\*/|"""(?:.|\n)*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])+\'|[{};]', re.S)
MENTION = re.compile(r"\b(?:[A-Z]\w*[.$])*([A-Z]\w*)[#.]([a-z]\w*)")


def mentions():
    """소스에서 메서드 바로 위 주석이 말하는 바닐라 메서드: (클래스 짧은 이름, 메서드) → Furnace 위치들."""
    out = collections.defaultdict(list)
    for path in glob.glob(SRC + "/**/*.java", recursive=True):
        with open(path, encoding="utf-8") as f:
            text = f.read()
        package = re.search(r"^package ([\w.]+);", text, re.M)[1].replace(".", "/") + "/"
        scopes, pending, head, last = [], [], "", 0           # scopes: ('c', 이름) 클래스, ('m', 이름) 메서드, ('b', '') 그 밖
        for m in SCAN.finditer(text):
            token, head, last = m[0], head + text[last:m.start()], m.end()
            in_method = any(kind == "m" for kind, _ in scopes)
            if token[:2] in ("//", "/*"):
                if not in_method and scopes:
                    pending += MENTION.findall(token)
            elif token == "{":
                line = " ".join(re.sub(r"@\w+(\s*\([^()]*\))?", "", head).split())
                kind = re.search(r"\b(?:class|interface|enum|record)\s+(\w+)", line)
                method = re.search(r"(\w+)\s*\(", line)
                if kind and "=" not in line[:kind.start()]:
                    scopes.append(("c", kind[1]))
                elif not in_method and scopes and scopes[-1][0] == "c":
                    name = method[1] if method and "=" not in line[:method.start()] and method[1] != "new" else "<clinit>"
                    owner = package + "$".join(n for _, n in scopes)
                    for mention in pending:
                        out[mention].append(f"{owner}#{'<init>' if name == scopes[-1][1] else name}")
                    scopes.append(("m", name))
                else:
                    scopes.append(("b", ""))
                pending, head = [], ""
            elif token == "}":
                scopes and scopes.pop()
                head = ""
            elif token == ";":
                method = re.search(r"(\w+)\s*\(", head)
                if not in_method and scopes and pending and method and "=" not in head[:method.start()]:
                    out_name = f"{package}{'$'.join(n for _, n in scopes)}#{method[1]}"
                    for mention in pending:
                        out[mention].append(out_name)
                if not in_method:
                    pending = []
                head = ""
    return out


class Finder:
    """바닐라 메서드 하나를 옮긴 Furnace 메서드를 짚는다: 짝 클래스의 같은 이름 → 주석이 가리킨 곳 → 본문이 매우 비슷한 곳."""

    def __init__(self, server_jar, ports):
        out = os.path.join(mcup.CACHE, "furnace", "method-tokens.tsv.gz")
        mcup.dump_tokens(server_jar, out, "org/domi/")
        self.ports, self.notes, self.words = ports, mentions(), collections.defaultdict(set)
        for owner, methods in mcup.read_tokens(out, None).items():
            for (name, _), tokens in methods.items():
                if generated(owner, name, tokens):
                    continue
                if name.startswith("lambda$"):
                    name = name[7:].split("$")[0]
                    name = {"new": "<init>", "static": "<clinit>"}.get(name, name)
                self.words[f"{owner}#{name}"] |= words(tokens)
        self.inside = collections.defaultdict(list)
        for place in self.words:
            self.inside[place.split("#")[0].split("$")[0]].append(place)
        self.count = collections.Counter(w for ws in self.words.values() for w in ws)

    def weight(self, ws):
        return sum(math.log(len(self.words) / (1 + self.count[w])) for w in ws if self.count[w])

    def alike(self, mine, place):
        theirs = self.words.get(place, set())
        return self.weight(mine & theirs) / ((self.weight(mine) or 1) + 0.3 * self.weight(theirs - mine))

    def homes(self, owner):
        """그 바닐라 클래스와 짝인 Furnace 클래스(안쪽 클래스는 같은 이름의 안쪽 클래스)."""
        if owner in self.ports:
            return self.ports[owner]
        inner = mcup.short(owner).split("$")[-1]
        tops = self.ports.get(owner.split("$")[0], ())
        return sorted({p.split("#")[0] for t in tops for p in self.inside[t.split("$")[0]] if p.split("#")[0].endswith("$" + inner)})

    def find(self, unit, mine):
        """(근거, 위치) 또는 None."""
        owner, name, _ = unit
        homes = self.homes(owner)
        if name in ("<init>", "<clinit>"):
            if mcup.short(owner).split("$")[-1].isdigit():
                return None                                              # 익명 클래스는 번호가 달라 이름으로 못 짚는다
            exact = [f"{h}#{name}" for h in homes if f"{h}#{name}" in self.words]
            if not exact:
                return None
            best = max(exact, key=lambda p: self.alike(mine, p))
            return "이름", best if len(self.words[best]) > 1 else best.split("#")[0]   # 빈 생성자(도우미 클래스)는 클래스까지만
        tops = self.ports.get(owner) or self.ports.get(owner.split("$")[0], ())
        near = sorted({p for t in tops for p in self.inside[t.split("$")[0]]})
        same = [p for p in near if p.endswith("#" + name)]
        if same:
            return "이름", max(same, key=lambda p: (p.split("#")[0] in homes, self.alike(mine, p)))
        noted = [p for p in self.notes.get((mcup.short(owner).split("$")[-1], name), ()) if p in self.words]
        if noted:
            return "주석", max(noted, key=lambda p: (p in near, self.alike(mine, p)))
        close = [p for p in near if self.alike(mine, p) >= 0.8] if len(mine) >= 5 else []
        return ("모양", max(close, key=lambda p: self.alike(mine, p))) if close else None


def place_text(place):
    """장부에 적는 위치. 익명 클래스는 번호가 자주 바뀌므로 감싸는 클래스까지만 적는다."""
    return re.sub(r"\$\d.*", "", place.replace("/", ".").replace(ROOT, "", 1))


# ───────────────────────── 할 일 세기 ─────────────────────────

class Work:
    """기준 판 → 목표 판에서 바뀐 것과 장부를 맞댄다. todo 는 장부에 아직 새 본문이 안 적힌 것이다."""

    def __init__(self, target, ledger=None):
        self.ledger = ledger or Ledger()
        self.ports = ported()
        self.a = Version(self.ledger.base)
        self.b = Version(target) if target != self.ledger.base else self.a
        self.diff = Diff(self.a, self.b) if self.a is not self.b else None
        self.todo, self.done = [], []
        for change in self.diff.changes if self.diff else ():
            (self.done if self.settled(change) else self.todo).append(change)

    def settled(self, change):
        """새 본문의 지문이 적혀 있으면 끝난 것이다. 메서드 줄이 없으면 클래스 줄(클래스 전체의 지문)을 본다."""
        side, unit = (self.b, change.new) if change.new else (self.a, change.old)
        want = digest(side.units[unit[0]][unit[1:]]) if change.new else GONE
        row = self.ledger.rows.get(side.key(*unit))
        if row:
            return row.print == want
        whole = self.ledger.rows.get(side.key(unit[0]))
        if whole is None:
            return False
        if change.new:
            return whole.print == digest(side.class_text(unit[0]))
        after = self.diff.classes.get(unit[0])                          # 사라진 메서드: 클래스가 남아 있으면 새 클래스의 줄을 본다
        if after in self.b.units:
            whole = self.ledger.rows.get(self.b.key(after))
            return whole is not None and whole.print == digest(self.b.class_text(after))
        return whole.print == GONE

    def row(self, change):
        """이 바뀜의 안내 줄: 옛 메서드 줄, 없으면 옛 클래스 줄."""
        for side, unit in ((self.a, change.old), (self.b, change.new)):
            if unit:
                row = self.ledger.rows.get(side.key(*unit)) or self.ledger.rows.get(side.key(unit[0]))
                if row:
                    return row
        return None

    def scoped(self, change):
        return in_scope((change.old or change.new)[0], self.ports)


def describe(change, base=False):
    """base 면 기준 판의 이름으로 적는다(장부에 없던 줄을 채울 때는 기준 판 본문을 본다)."""
    unit = change.old if base else change.new or change.old
    return f"{change.kind}\t{unit[0]}\t{unit[1]}\t{unit[2]}"


# ───────────────────────── 명령 ─────────────────────────

def cmd_fill(o):
    """기준 판 → 목표 판에서 바뀌는데 장부에 줄이 없는 것을 기준 판의 지문으로 채운다. 못 짚은 것은 목록으로 남긴다."""
    work = Work(o.target)
    finder = Finder(o.server_jar, work.ports)
    filled, rest = collections.Counter(), []
    for change in work.todo:
        if change.old is None or work.row(change):
            continue
        owner, name, desc = change.old
        found = finder.find(change.old, work.a.words[change.old]) if work.scoped(change) else None
        if found is None:
            rest.append(change)
            continue
        row = Row(work.a.key(*change.old), digest(work.a.units[owner][(name, desc)]), "옮김", found[0], place_text(found[1]))
        work.ledger.put(row, area(owner))
        filled[found[0]] += 1
    work.ledger.save()
    print(f"{work.a.name} → {work.b.name}: 기계가 짚어 적은 줄 {sum(filled.values())}개 {dict(filled)}, 사람이 볼 것 {len(rest)}개")
    if o.list:
        for change in rest:
            print(describe(change, base=True))


def select(units, pattern):
    """'짧은클래스.메서드(서술자)' 를 찾는다. 서술자는 생략할 수 있고, 클래스 줄은 '클래스.*' 다."""
    owner, _, method = pattern.partition(".")
    owners = [u for u in units if u == owner or mcup.short(u) == owner]
    if len(owners) > 1:
        raise ValueError(f"{owner}: 같은 이름의 클래스가 여럿이다 — 패키지까지 적는다: {', '.join(owners)}")
    if not owners:
        return None, []
    name, paren, desc = method.partition("(")
    return owners[0], [(n, d) for n, d in units[owners[0]] if n == name and (not paren or mcup.plain_desc(d) == mcup.plain_desc(paren + desc))]


def record(ledger, side, line, places):
    """'이름<TAB>상태<TAB>위치' 한 줄을 장부에 적는다. 그 판에 없는 메서드는 --gone 으로만 적을 수 있다."""
    pattern, state, where = (x.strip() for x in line.split("\t"))
    if state not in STATES:
        raise ValueError(f"상태는 {', '.join(STATES)} 가운데 하나다: {line}")
    owner, found = select(side.units, pattern)
    if pattern.endswith(".*"):
        targets = [(side.key(owner), side.class_text(owner))] if owner else []
    else:
        targets = [(side.key(owner, n, d), side.units[owner][(n, d)]) for n, d in found]
    if not targets:
        raise ValueError(f"{side.name} 에 없는 바닐라 메서드: {pattern}")
    for key, text in targets:
        row, problem = parse("\t".join((key, digest(text), state, "사람", where)))
        problem = problem or next((f"없는 Furnace 위치: {p}" for p in places.missing(row)), None)
        if problem:
            raise ValueError(f"{pattern}: {problem}")
        ledger.put(row, area(owner))
    return len(targets)


def keep(work, pattern):
    """이미 적힌 상태와 위치를 그대로 두고, 새 본문을 보았다고만 적는다."""
    ledger, target = work.ledger, work.b.name
    owner, found = select(work.b.units, pattern)
    if owner and pattern.endswith(".*"):
        before = next((a for a, b in work.diff.classes.items() if b == owner), None) if work.diff else owner
        jobs = [(work.b.key(owner), work.b.class_text(owner), before and ledger.rows.get(work.a.key(before)))]
    else:
        changes = {c.new: c for c in work.todo if c.new}
        jobs = [(work.b.key(owner, *u), work.b.units[owner][u], work.row(changes[(owner, *u)]) if (owner, *u) in changes else None) for u in found]
    if not jobs:
        raise ValueError(f"{target} 에 없는 바닐라 메서드: {pattern}")
    for key, text, row in jobs:
        if row is None:
            raise ValueError(f"{pattern}: 물려받을 줄이 없거나 이미 끝났다 — --at, --table, --na, --missing 가운데 하나를 준다")
        ledger.put(Row(key, digest(text), row.state, "사람", row.where), area(owner))
    return len(jobs)


def cmd_done(o):
    ledger = Ledger()
    side, places, count, errors = Version(o.mc or ledger.base), Places(), 0, []
    if o.gone:
        old = Version(ledger.base)
        for pattern in o.what:
            owner, found = select(old.units, pattern)
            keys = [old.key(owner)] if owner and pattern.endswith(".*") else [old.key(owner, n, d) for n, d in found]
            if not keys:
                errors.append(f"{old.name} 에 없는 바닐라 메서드: {pattern}")
            for key in keys:
                ledger.put(Row(key, GONE, "해당없음", "사람", f"{side.name} 에서 사라져 정리함"), area(owner))
                count += 1
    else:
        if o.batch:
            with open(o.batch, encoding="utf-8") as f:
                lines = [x.rstrip("\n") for x in f if x.strip() and not x.startswith("#")]
        else:
            given = [(s, w) for s, w in (("옮김", o.at), ("표", o.table), ("해당없음", o.na), ("빠짐", o.missing)) if w]
            if len(given) > 1 or not o.what or not (given or o.mc):
                sys.exit("바닐라 메서드와 함께 --at, --table, --na, --missing 가운데 하나를 준다. 위치가 그대로면 --mc 만 준다")
            lines = [f"{w}\t{given[0][0]}\t{given[0][1]}" for w in o.what] if given else []
            work = None if given else Work(o.mc, ledger)          # 이름을 여럿 주어도 두 판은 한 번만 읽는다
            for pattern in o.what if not given else ():
                try:
                    count += keep(work, pattern)
                except ValueError as e:
                    errors.append(str(e))
        for line in lines:
            try:
                count += record(ledger, side, line, places)
            except ValueError as e:
                errors.append(str(e))
    if errors:
        sys.exit("\n".join(errors) + f"\n{len(errors)}줄이 틀려 아무것도 적지 않았다")
    ledger.save()
    print(f"{side.name} 본문으로 {count}줄 적음")


def summary(rows):
    count = collections.Counter(r.state for r in rows)
    return " ".join(f"{s} {count[s]}" for s in STATES)


def cmd_status(o):
    ledger = Ledger()
    print(f"기준 판 {ledger.base}, 장부 {len(ledger.rows)}줄")
    for name, _ in AREAS:
        print(f"  {name:8} {summary(r for k, r in ledger.rows.items() if ledger.areas[k] == name)}")
    basis = collections.Counter(r.basis for r in ledger.rows.values())
    print("  근거     " + " ".join(f"{b} {basis[b]}" for b in BASES))
    places = Places()
    lost = [(r, p) for r in ledger.rows.values() for p in places.missing(r)]
    if lost:
        print(f"  소스에서 못 찾는 위치 {len(lost)}개: " + ", ".join(sorted({p for _, p in lost})[:20]))
    for target in o.target:
        work = Work(target, ledger)
        for title, scoped in (("이식 표시가 있는 클래스", True), ("표시가 없는 클래스", False)):
            todo = [c for c in work.todo if work.scoped(c) == scoped]
            known = [work.row(c) for c in todo if c.old]
            print(f"{ledger.base} → {target}, {title}: 바뀐 것 {len(todo) + sum(work.scoped(c) == scoped for c in work.done)}, 남은 일 {len(todo)}")
            print(f"  있던 메서드 {len(known)} ({summary(r for r in known if r)} · 장부에 없음 {sum(r is None for r in known)}), "
                  f"새 메서드 {sum(c.old is None for c in todo)}")
        count = collections.Counter(packs.pack((c.new or c.old)[0]) for c in work.todo)
        print("  묶음마다 남은 일: " + ", ".join(f"{n} {count[n]}" for n in packs.NAMES))


def cmd_todo(o):
    """남은 일 목록(바닐라 이름이 나온다 — 커밋하거나 공유하지 않는다)."""
    work = Work(o.target)
    for change in sorted(work.todo, key=lambda c: (c.new or c.old)):
        row = work.row(change)
        if o.unknown and (row or change.old is None):
            continue
        if o.area and area((change.new or change.old)[0]) != o.area:
            continue
        if o.pack and packs.pack((change.new or change.old)[0]) != o.pack:
            continue
        print(describe(change, base=o.unknown) + "\t" + ("\t".join((row.state, row.where)) if row else "장부에 없음\t"))


def limit_path():
    return os.path.join(DIR, "REMAINING")


def limit(target):
    """새 판을 올리는 동안만 있는 상한(`REMAINING`: 판<TAB>수). 없으면 0 — 남은 일이 하나도 없어야 한다."""
    if os.path.exists(limit_path()):
        with open(limit_path(), encoding="utf-8") as f:
            for line in f:
                if not line.startswith("#") and line.split("\t")[0] == target:
                    return int(line.split("\t")[1])
    return 0


def lower(target, count):
    """상한을 지금 남은 수로 낮춘다. 올리지는 않는다. 0 이면 파일을 지운다."""
    if count >= limit(target):
        return
    if count == 0:
        os.remove(limit_path())
        return
    with open(limit_path(), encoding="utf-8") as f:
        head = [x for x in f if x.startswith("#")]
    with open(limit_path(), "w", encoding="utf-8") as f:
        f.writelines(head + [f"{target}\t{count}\n"])


def cmd_check(o):
    """목표 판까지 남은 일이 없는지. 하나라도 있으면 실패한다(올리는 중인 판은 REMAINING 의 수보다 많으면 실패한다)."""
    ledger = Ledger()
    problems = list(ledger.problems)
    places = Places()
    target = o.target or ledger.base
    work = Work(target, ledger)
    prints = {}
    for side in {id(work.a): work.a, id(work.b): work.b}.values():
        for owner, units in side.units.items():
            prints.setdefault(side.key(owner), set()).add(digest(side.class_text(owner)))
            for (n, d), text in units.items():
                prints.setdefault(side.key(owner, n, d), set()).add(digest(text))
    for row in ledger.rows.values():
        if row.print != GONE and row.print not in prints.get(row.key, ()):
            problems.append(f"{row.key}: {work.a.name}·{work.b.name} 어느 쪽 본문의 지문도 아니다({row.where})")
        if target != ledger.base:
            problems += [f"소스에 없는 위치: {p}" for p in places.missing(row)]
    print("\n".join(problems[:50]))
    print(f"{ledger.base} → {target}: 장부 {len(ledger.rows)}줄, 잘못된 줄 {len(problems)}, 남은 일 {len(work.todo)}")
    allowed = limit(target)
    if allowed:
        print(f"올리는 중인 판이다: 남은 일이 {allowed}개를 넘으면 실패한다. 이 판은 아직 공개할 수 없다")
        if o.lower and not problems:
            lower(target, len(work.todo))
    if problems or len(work.todo) > allowed:
        sys.exit(1)


def cmd_advance(o):
    """남은 일이 0 이면 기준 판을 목표 판으로 옮긴다: 이름만 바뀐 메서드의 열쇠를 바꾸고 사라진 줄을 지운다."""
    work = Work(o.target)
    if work.todo or work.ledger.problems:
        sys.exit(f"아직 남은 일이 {len(work.todo)}개다 — mcup.py status {o.target}")
    old, ledger = dict(work.ledger.rows), work.ledger
    areas = dict(ledger.areas)
    ledger.rows, ledger.areas = {}, {}
    for owner, units in work.b.units.items():                           # 새 판의 열쇠·지문으로 이미 적힌 줄
        for key, text in [(work.b.key(owner), work.b.class_text(owner))] + [(work.b.key(owner, *k), t) for k, t in units.items()]:
            if key in old and old[key].print == digest(text):
                ledger.put(old[key], area(owner))
    for before, after in work.diff.moves.items():
        key = work.b.key(*after)
        row = old.get(work.a.key(*before))
        if row and key not in ledger.rows:
            ledger.put(row._replace(key=key, print=digest(work.b.units[after[0]][after[1:]])), area(after[0]))
    for before, after in work.diff.classes.items():                     # 본문은 그대로이고 이름만 바뀐 클래스의 클래스 줄
        row = old.get(work.a.key(before)) if before in work.a.units and after in work.b.units else None
        if row and work.b.key(after) not in ledger.rows:
            ledger.put(row._replace(key=work.b.key(after), print=digest(work.b.class_text(after))), area(after))
    ledger.base = o.target
    ledger.save()
    print(f"기준 판 {work.a.name} → {o.target}, 장부 {len(old)}줄 → {len(ledger.rows)}줄")


def cmd_tidy(o):
    """병합으로 겹친 열쇠를 정리한다: 기준 판의 지문이 아닌(더 새 판을 보고 적은) 줄을 남긴다. 그래도 둘이면 멈춘다."""
    by_key, areas = collections.defaultdict(set), {}
    for path in sorted(glob.glob(os.path.join(DIR, "*.tsv"))):
        with open(path, encoding="utf-8") as f:
            for line in f:
                row, _ = parse(line.rstrip("\n")) if not line.startswith("#") and line.strip() else (None, None)
                if row:
                    by_key[row.key].add(row)
                    areas[row.key] = os.path.basename(path)[:-4]
    ledger = Ledger()
    base = Version(ledger.base)
    old = {base.key(o_, n, d): digest(t) for o_, units in base.units.items() for (n, d), t in units.items()}
    old.update((base.key(o_), digest(base.class_text(o_))) for o_ in base.units)
    clash, fixed = [], 0
    for key, rows in by_key.items():
        if len(rows) > 1:
            newer = {r for r in rows if r.print != old.get(key)} or {r for r in rows if r.basis == "사람"}
            if len(newer) != 1:
                clash.append(key + ": " + " / ".join(r.state + " " + r.where for r in sorted(rows)))
                continue
            rows, fixed = newer, fixed + 1
        ledger.put(next(iter(rows)), areas[key])
    if clash:
        sys.exit("\n".join(clash) + f"\n{len(clash)}개는 무엇이 맞는지 알 수 없다 — 틀린 줄을 지우고 다시 돌린다")
    ledger.save()
    print(f"겹친 줄 {fixed}개를 정리함")


def cmd_lint(_):
    """바닐라 jar 없이 보는 검사: 형식, 겹친 열쇠, Mojang 이름."""
    ledger = Ledger()
    if ledger.problems:
        sys.exit("\n".join(ledger.problems))
    print(f"장부 {len(ledger.rows)}줄 형식 이상 없음")


def add_commands(sub):
    c = sub.add_parser("fill"); c.add_argument("target"); c.add_argument("--server-jar", required=True)
    c.add_argument("--list", action="store_true"); c.set_defaults(run=cmd_fill)
    c = sub.add_parser("done"); c.add_argument("what", nargs="*"); c.add_argument("--mc"); c.add_argument("--batch")
    c.add_argument("--at"); c.add_argument("--table"); c.add_argument("--na"); c.add_argument("--missing")
    c.add_argument("--gone", action="store_true"); c.set_defaults(run=cmd_done)
    c = sub.add_parser("status"); c.add_argument("target", nargs="*"); c.set_defaults(run=cmd_status)
    c = sub.add_parser("todo"); c.add_argument("target"); c.add_argument("--area", choices=[n for n, _ in AREAS])
    c.add_argument("--pack", choices=packs.NAMES)
    c.add_argument("--unknown", action="store_true"); c.set_defaults(run=cmd_todo)
    c = sub.add_parser("check"); c.add_argument("target", nargs="?")
    c.add_argument("--lower", action="store_true"); c.set_defaults(run=cmd_check)
    c = sub.add_parser("advance"); c.add_argument("target"); c.set_defaults(run=cmd_advance)
    c = sub.add_parser("tidy"); c.set_defaults(run=cmd_tidy)
    c = sub.add_parser("lint"); c.set_defaults(run=cmd_lint)
