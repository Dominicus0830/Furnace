#!/usr/bin/env python3
"""마크 버전업 지도(mcup) 1단계: 판 사이에 무엇이 얼마나 바뀌는지, Furnace 의 어디를 고쳐야 하는지 센다. 읽기 전용이다.

  mcup.py prepare 1.21.1 1.21.4 …     판마다 바닐라 jar 를 메서드 토큰으로 푼다(먼저 vanilla-extract 로 jar 를 준비해 둔다)
  mcup.py hop 1.21.1 1.21.4           두 판 사이 변화: 옮겨진·이름만 바뀐·본문이 바뀐·사라진·새 메서드와 고친 명령 수
  mcup.py route 1.21.1,1.21.4,1.21.8  거치는 판마다 일의 양과 합계
  mcup.py ledger 1.21.1 1.21.4 --server-jar <furnace 서버 클래스 jar>
                                      바뀐 메서드 가운데 Furnace 가 이식한 클래스의 것, 그중 Furnace 메서드까지 자동으로 짚은 것
  mcup.py shim 1.21.1 1.21.4          사람이 쓴 연결 줄(명세·이식·연결 파일)이 새 판 Paper 서버에서 그대로 통하는지

입력·출력은 모두 개발자 캐시(~/.cache/furnace-vanilla-extract)에 둔다. 바닐라 이름이 든 목록(--list)은 커밋하거나 공유하지 않는다.
설명과 1.21.1 → 26.4.1 실측값: docs/roadmap/version-upgrade-tooling-2026-12-24.md
"""
import argparse
import collections
import difflib
import glob
import gzip
import hashlib
import os
import re
import subprocess
import sys

CACHE = os.environ.get("FURNACE_VANILLA_CACHE", os.path.expanduser("~/.cache/furnace-vanilla-extract"))
HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
# 서버 동작과 무관하거나(데이터 생성기·게임 시험·계측) 다른 길로 옮기는(데이터 고침) 바닐라 코드
SKIP = re.compile(r"net/minecraft/(data|gametest|util/datafix|util/profiling|client|realms)/")
MIN_BODY = 4          # 이보다 짧은 본문은 getter 류라 "같은 본문" 을 짝짓기 근거로 쓰지 않는다


def short(owner):
    return owner.rsplit("/", 1)[-1]


def plain_desc(desc, renamed=None):
    """서술자에서 패키지를 떼고 이름이 바뀐 클래스는 새 이름으로 — 옮겨지기만 한 형식은 같은 서술자가 된다."""
    renamed = renamed or {}
    return re.sub(r"L(?:[^;]*/)?([^;/]+);", lambda m: "L" + renamed.get(m[1], m[1]) + ";", desc)


# ───────────────────────── 메서드 토큰 ─────────────────────────

def token_path(name):
    return os.path.join(CACHE, name, "method-tokens.tsv.gz")


def dump_tokens(jar, out, prefix):
    # 클래스 파일을 읽기만 하므로 26.x(Java 25 클래스)도 Java 21 과 asm 9.8 이상이면 된다
    # 캐시에는 다른 도구가 받은 옛 asm 도 있다(Java 21 클래스를 못 읽는다) — 경로 순서가 아니라 판 번호로 가장 새 것을 고른다
    asm = [(tuple(map(int, m[1].split("."))), p) for p in glob.glob(os.path.expanduser("~/.gradle/caches/**/asm-9.*.jar"), recursive=True)
           if (m := re.search(r"/asm-([0-9.]+)\.jar$", p))]
    if not asm:
        sys.exit("asm jar 를 못 찾았다 — ./gradlew -PskipOracle=true :vanilla-extract:installDist 를 먼저 돌린다")
    java = os.path.join(os.environ["JAVA_HOME"], "bin", "java") if os.environ.get("JAVA_HOME") else "java"
    os.makedirs(os.path.dirname(out), exist_ok=True)
    subprocess.run([java, "-cp", max(asm)[1], os.path.join(HERE, "MethodTokens.java"), jar, out, prefix], check=True)


def read_tokens(path, skip=SKIP):
    """클래스 → {(메서드, 서술자): 토큰}. 번호만 다른 람다는 이름 하나로 묶는다."""
    lists = collections.defaultdict(lambda: collections.defaultdict(list))
    with gzip.open(path, "rt", encoding="utf-8") as f:
        for line in f:
            owner, name, desc, tokens = line.rstrip("\n").split("\t")[:4]
            if skip and skip.match(owner):
                continue
            if name.startswith("lambda$"):
                name = re.sub(r"\$\d+$", "", name)
            lists[owner][(name, desc)].append(tokens)
    return {o: {k: " ## ".join(sorted(v)) for k, v in ms.items()} for o, ms in lists.items()}


def vanilla(version):
    path = token_path(version)
    if not os.path.isfile(path):
        sys.exit(f"{version} 의 메서드 토큰이 없다 — mcup.py prepare {version}")
    return read_tokens(path)


# ───────────────────────── 짝짓기와 분류 ─────────────────────────

def match_classes(a, b):
    """옛 클래스 → 새 클래스. 같은 이름, 패키지만 옮김(짧은 이름이 하나뿐), 이름까지 바뀜(본문 절반 이상이 같음) 순서로 잇는다."""
    same = {o: o for o in a if o in b}
    fresh = collections.defaultdict(list)
    for o in b:
        if o not in a:
            fresh[short(o)].append(o)
    moved = {o: fresh[short(o)][0] for o in a if o not in b and len(fresh[short(o)]) == 1}
    taken = set(moved.values())
    gone = [o for o in a if o not in same and o not in moved]
    new = [o for o in b if o not in a and o not in taken]

    def bodies(classes, o):
        return collections.Counter((n, hashlib.md5(t.encode()).digest()[:8])
                                   for (n, _), t in classes[o].items() if len(t.split()) > MIN_BODY)

    new_bodies = {o: bodies(b, o) for o in new}
    index = collections.defaultdict(set)
    for o, c in new_bodies.items():
        for key in c:
            index[key].add(o)
    scored = []
    for o in gone:
        mine = bodies(a, o)
        if sum(mine.values()) < 2:
            continue
        for other in set().union(*(index[k] for k in mine)):
            theirs = new_bodies[other]
            score = sum((mine & theirs).values()) / max(sum(mine.values()), sum(theirs.values()))
            if score >= 0.5:
                scored.append((score, o, other))
    renamed, used = {}, set()
    for _, o, other in sorted(scored, reverse=True):
        if o not in renamed and other not in used:
            renamed[o] = other
            used.add(other)
    result = {**same, **moved, **renamed}
    for o in gone:                                    # 안쪽 클래스는 바깥 클래스를 따라간다
        outer, _, inner = o.partition("$")
        if o not in result and inner and result.get(outer, "") + "$" + inner in b:
            result[o] = renamed[o] = result[outer] + "$" + inner
    return result, moved, renamed


def edit_size(old, new):
    """고친(넣고 뺀) 명령 수."""
    x, y = old.split(), new.split()
    if len(x) * len(y) > 4_000_000:
        return abs(len(x) - len(y)) + 50              # 너무 긴 표 초기화 — 크기 차이로 대신한다
    ops = difflib.SequenceMatcher(None, x, y, autojunk=False).get_opcodes()
    return sum(max(i2 - i1, j2 - j1) for tag, i1, i2, j1, j2 in ops if tag != "equal")


class Hop:
    """두 판의 비교. changes: (옛 클래스, 메서드, 서술자) → (종류, 고친 명령 수). 종류 = body·desc·renamed·gone·gone_class."""

    def __init__(self, a, b):
        self.classes, self.moved, self.renamed = match_classes(a, b)
        names = {short(o): short(n) for o, n in self.renamed.items()}
        self.changes, self.new_methods, self.new_method_size = {}, 0, 0
        for owner, methods in a.items():
            if owner not in self.classes:
                for key, t in methods.items():
                    self.changes[(owner, *key)] = ("gone_class", len(t.split()))
                continue
            left = {(n, plain_desc(d)): t for (n, d), t in b[self.classes[owner]].items()}
            unmatched = []
            for (name, desc), old in methods.items():
                old = self._rename_types(old, names)
                new = left.pop((name, plain_desc(desc, names)), None)
                if new is None:
                    unmatched.append((name, desc, old))
                elif new != old:
                    self.changes[(owner, name, desc)] = ("body", edit_size(old, new))
            for name, desc, old in unmatched:
                same_body = [k for k, t in left.items() if t == old and len(old.split()) > MIN_BODY]
                same_name = [k for k in left if k[0] == name]
                if len(same_body) == 1:
                    left.pop(same_body[0])
                    self.changes[(owner, name, desc)] = ("renamed", 0)
                elif same_name:
                    size, key = min((edit_size(old, left[k]), k) for k in same_name)
                    left.pop(key)
                    self.changes[(owner, name, desc)] = ("desc", size)
                else:
                    self.changes[(owner, name, desc)] = ("gone", len(old.split()))
            self.new_methods += len(left)
            self.new_method_size += sum(len(t.split()) for t in left.values())
        known = set(self.classes.values())
        self.new_classes = [o for o in b if o not in known]
        self.new_class_size = sum(len(t.split()) for o in self.new_classes for t in b[o].values())

    @staticmethod
    def _rename_types(tokens, names):
        if not names:
            return tokens
        return re.sub(r"(?<!\S)(t\d+:|c:)(\S+)", lambda m: m[1] + names.get(m[2], m[2]), tokens)

    def edited(self):
        return sum(size for kind, size in self.changes.values() if kind in ("body", "desc"))

    def work(self):
        """옮길 일의 양(명령 수): 고친 명령 + 새 메서드 + 새 클래스."""
        return self.edited() + self.new_method_size + self.new_class_size


def size_buckets(changes):
    out = collections.Counter()
    for kind, size in changes:
        if kind in ("body", "desc"):
            out["1~3" if size <= 3 else "4~10" if size <= 10 else "11~30" if size <= 30 else "31+"] += 1
    return {k: out[k] for k in ("1~3", "4~10", "11~30", "31+")}


# ───────────────────────── 명령 ─────────────────────────

def cmd_prepare(o):
    for v in o.versions:
        work = os.path.join(CACHE, v, "work")
        jar = next((p for p in (os.path.join(work, n) for n in ("server-mojmap.jar", "server-inner.jar")) if os.path.isfile(p)), None)
        if jar is None:
            sys.exit(f"{v} 의 서버 jar 가 없다 — ./gradlew -PskipOracle=true :vanilla-extract:run -Pmc={v} -Pmode=sig-table")
        dump_tokens(jar, token_path(v), "net/minecraft/")
        print(f"{v}: 준비됨")


def cmd_hop(o):
    h = Hop(vanilla(o.a), vanilla(o.b))
    kinds = collections.Counter(kind for kind, _ in h.changes.values())
    print(f"{o.a} → {o.b}")
    print(f"  클래스: 패키지만 옮김 {len(h.moved)}, 이름까지 바뀜 {len(h.renamed)}, 새로 생김 {len(h.new_classes)}")
    print(f"  메서드: 본문 바뀜 {kinds['body']}, 인자·반환형 바뀜 {kinds['desc']}, 이름만 바뀜 {kinds['renamed']}, "
          f"사라짐 {kinds['gone'] + kinds['gone_class']}, 새로 생김(있던 클래스) {h.new_methods}")
    print(f"  바뀐 메서드의 고친 명령 수: {size_buckets(h.changes.values())}")
    print(f"  일의 양(명령 수): 고침 {h.edited()} + 새 메서드 {h.new_method_size} + 새 클래스 {h.new_class_size} = {h.work()}")
    if o.list:
        for key, (kind, size) in sorted(h.changes.items()):
            print("\t".join((kind, str(size), *key)))


def cmd_route(o):
    for route in o.routes:
        stops = route.split(",")
        works = [Hop(vanilla(a), vanilla(b)).work() for a, b in zip(stops, stops[1:])]
        print(" → ".join(stops))
        print("  구간별 " + ", ".join(f"{b} {w}" for b, w in zip(stops[1:], works)) + f" · 합계 {sum(works)}")


def cmd_ledger(o):
    out = os.path.join(CACHE, "furnace", "method-tokens.tsv.gz")
    dump_tokens(o.server_jar, out, "org/domi/")
    server, a, h = read_tokens(out, None), vanilla(o.a), Hop(vanilla(o.a), vanilla(o.b))
    port_map = os.path.join(REPO, "build", "vanilla-port-map.tsv")
    if not os.path.isfile(port_map):
        sys.exit("대응표가 없다 — python3 tools/vanilla-port/vanilla-port-map.py")
    ported = collections.defaultdict(set)
    with open(port_map, encoding="utf-8") as f:
        for line in f:
            v, furnace, _ = line.rstrip("\n").split("\t")
            ported[v.replace(".", "/")].add(furnace.replace(".", "/").split("$")[0])
    nested = collections.defaultdict(list)
    for owner in server:
        nested[owner.split("$")[0]].append(owner)

    def furnace_names(vanilla_class):
        tops = ported.get(vanilla_class) or ported.get(vanilla_class.split("$")[0], ())
        return {name for top in tops for c in nested[top] for name, _ in server[c]}

    in_scope, pointed = [], 0
    for (owner, name, desc), change in h.changes.items():
        if owner not in ported and owner.split("$")[0] not in ported:
            continue
        if change[0] == "renamed" or name.startswith("lambda$") or name == "<clinit>" or len(a[owner][(name, desc)].split()) <= MIN_BODY:
            continue
        in_scope.append(change)
        pointed += name != "<init>" and name in furnace_names(owner)
    print(f"{o.a} → {o.b}: 바뀐 바닐라 메서드 {sum(k != 'renamed' for k, _ in h.changes.values())}개 가운데 "
          f"Furnace 가 이식한 클래스의 것 {len(in_scope)}개")
    print(f"  Furnace 의 같은 이름 메서드까지 자동으로 짚음 {pointed}개, 클래스까지만 짚음 {len(in_scope) - pointed}개")
    print(f"  고친 명령 수: {size_buckets(in_scope)}, 사라짐 {sum(k.startswith('gone') for k, _ in in_scope)}")


def read_signatures(version):
    path = os.path.join(CACHE, version, "sig-table-paper-server.tsv.gz")
    if not os.path.isfile(path):
        sys.exit(f"{version} 의 Paper 서버 서명표가 없다 — tools/cloud/prepare-shim-env.sh {version}")
    out = collections.defaultdict(lambda: collections.defaultdict(set))
    with gzip.open(path, "rt", encoding="utf-8") as f:
        for line in f:
            r = line.rstrip("\n").split("\t")
            if r[0] == "C":
                out[r[2]]
            elif r[0] in ("M", "F"):
                out[r[2]][r[3]].add(r[4])
    return out


def link_lines():
    """사람이 관리하는 연결 줄: (NMS 클래스, 멤버 이름)."""
    spec = os.path.join(REPO, "furnace-compat-paper", "src", "shimspec")
    for path in sorted(glob.glob(spec + "/*.spec") + glob.glob(spec + "/ports-*/*.ports") + glob.glob(spec + "/links-*/*.links")):
        owner = None
        with open(path, encoding="utf-8") as f:
            for line in f:
                text = line.split("#")[0].strip()
                head = re.match(r"(class|ref|enum|import)\s+(\S+)", text)
                if head:
                    owner = None if head[1] == "import" else head[2].replace(".", "/")
                    continue
                member = re.match(r"(?:static )?([\w$<>]+)", text)
                if owner and member:
                    yield owner, member[1]


def cmd_shim(o):
    old, new = read_signatures(o.a), read_signatures(o.b)
    classes, _, renamed = match_classes(vanilla(o.a), vanilla(o.b))
    names = {short(x): short(y) for x, y in renamed.items()}
    moved = collections.defaultdict(list)
    for c in new:
        if c not in old:
            moved[short(c)].append(c)
    count = collections.Counter()
    for owner, member in link_lines():
        if member not in old.get(owner, {}):
            count["그 클래스가 직접 선언하지 않음(물려받음·Furnace 전용)"] += 1
            continue
        target = owner if owner in new else classes.get(owner)
        if target not in new:
            target = moved[short(owner)][0] if len(moved[short(owner)]) == 1 else None
        if target is None:
            count["손: 클래스가 사라짐"] += 1
        elif member not in new[target]:
            count["손: 멤버가 사라짐"] += 1
        elif {plain_desc(d, names) for d in old[owner][member]} & {plain_desc(d) for d in new[target][member]}:
            count["그대로" if target == owner else "클래스 이름만 기계로 바꾸면 됨"] += 1
        else:
            count["손: 인자·반환형이 바뀜"] += 1
    print(f"{o.a} → {o.b}: 연결 줄 {sum(count.values())}개")
    for kind, n in count.most_common():
        print(f"  {kind}: {n}")


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = p.add_subparsers(required=True)
    c = sub.add_parser("prepare"); c.add_argument("versions", nargs="+"); c.set_defaults(run=cmd_prepare)
    c = sub.add_parser("hop"); c.add_argument("a"); c.add_argument("b"); c.add_argument("--list", action="store_true"); c.set_defaults(run=cmd_hop)
    c = sub.add_parser("route"); c.add_argument("routes", nargs="+"); c.set_defaults(run=cmd_route)
    c = sub.add_parser("ledger"); c.add_argument("a"); c.add_argument("b"); c.add_argument("--server-jar", required=True); c.set_defaults(run=cmd_ledger)
    c = sub.add_parser("shim"); c.add_argument("a"); c.add_argument("b"); c.set_defaults(run=cmd_shim)
    import ledger                      # 이식 장부 명령: fill·done·status·todo·check·advance·tidy·lint
    ledger.add_commands(sub)
    import cards                       # 작업 카드
    cards.add_commands(sub)
    o = p.parse_args()
    o.run(o)


if __name__ == "__main__":
    main()
