#!/usr/bin/env python3
"""다른 판의 서명표로 shim 생성기를 끝까지 돌려 "못 만드는 것"의 목록을 뽑는다(버전업 설계 M4).

  tools/cloud/prepare-shim-env.sh <지금 판>; tools/cloud/prepare-shim-env.sh <새 판>     # 먼저 한 번
  python3 tools/mcup/mcup.py prepare <지금 판> <새 판>
  python3 tools/mcup/shimtry.py <새 판> [--work 폴더] [--gradle-arg=-I --gradle-arg=mirror.gradle]

저장소는 건드리지 않는다. 임시 작업 트리(HEAD)를 만들어 그 안에서만 판 번호를 바꾸고, 옮겨지거나 이름이 바뀐 클래스는
기계로 고쳐 쓴 뒤, 생성기가 거부하는 연결 줄을 하나씩 빼 가며 잠금 → 소스 생성 → 컴파일 → 전체 껍데기 순서로 돌린다.
결과(<work>/report/)의 problems.tsv 는 "단계, 파일, 줄, 종류" 뿐이고, 새 판의 Mojang 이름이 든 log 는 커밋하지 않는다.
"""
import argparse
import collections
import difflib
import glob
import gzip
import os
import re
import shutil
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
sys.path.insert(0, HERE)
import mcup  # noqa: E402

SPEC = "furnace-compat-paper/src/shimspec"
CLASSES = "furnace-compat-paper/build/classes/java/main"
PORT_LINKS = "furnace-compat-paper/build/generated/ports/links"
ADDED = "zz-shimtry.spec"                       # 생성기가 "class 줄을 더하라" 한 클래스를 모으는 임시 명세
MAX_ROUNDS = 400


def git(*args, cwd=REPO):
    return subprocess.run(["git", *args], cwd=cwd, check=True, capture_output=True, text=True).stdout.strip()


def read(path):
    with open(path, encoding="utf-8", newline="") as f:
        return f.read()


def write(path, text):
    with open(path, "w", encoding="utf-8", newline="") as f:
        f.write(text)


class Try:
    def __init__(self, o):
        self.new = o.version
        self.old = re.search(r"^mc\.version=(\S+)", read(os.path.join(REPO, "gradle/minecraft.properties")), re.M)[1]
        self.work = os.path.abspath(o.work or os.path.join(mcup.CACHE, "shimtry", self.new))
        self.tree = os.path.join(self.work, "tree")
        self.report = os.path.join(self.work, "report")
        self.gradle_args = o.gradle_arg
        self.problems = []                      # (단계, 파일, 줄, 종류)
        self.counts = collections.Counter()
        self.enums = None

    def path(self, *p):
        return os.path.join(self.tree, *p)

    # ───── 준비 ─────

    def setup(self):
        shutil.rmtree(self.tree, ignore_errors=True)
        git("worktree", "prune")
        shutil.rmtree(self.report, ignore_errors=True)
        shutil.rmtree(os.path.join(self.work, "base-classes"), ignore_errors=True)
        os.makedirs(self.report)
        git("worktree", "add", "--detach", self.tree, "HEAD")
        # 전체 껍데기 단계는 호환 계층 클래스를 읽는다. 새 판에서는 컴파일이 안 되므로 지금 판으로 먼저 만들어 둔다.
        code, _ = self.gradle("base", ":furnace-compat-paper:compileJava")
        if code:
            sys.exit(f"지금 판 컴파일 실패 — {self.report}/base.log")
        shutil.copytree(self.path(CLASSES), os.path.join(self.work, "base-classes"), dirs_exist_ok=True)
        prop = self.path("gradle/minecraft.properties")
        write(prop, re.sub(r"^mc\.version=\S+", "mc.version=" + self.new, read(prop), flags=re.M))
        for p in glob.glob(self.path(SPEC, f"*{self.old}*")):
            os.rename(p, p.replace(self.old, self.new))
        ids = self.path("furnace-server/src/main/resources/entity_data", f"ids-{self.old}.txt")
        shutil.copy(ids, ids.replace(self.old, self.new))
        # 참조 틀 검사는 새 판으로 컴파일한 틀이 있어야 뜻이 있다. 지금 판 틀과 견주게 되므로 임시 트리에서만 건너뛴다
        # (ref 줄 자체는 잠금 단계가 새 판 서명표와 맞춰 본다).
        main = self.path("furnace-compat-paper/src/shimgen/java/org/domi/furnace/compat/shimgen/FullShells.java")
        line = "List<String> refProblems = ShellRefChecks.check(g, classes);"
        write(main, read(main).replace(line, "List<String> refProblems = List.of();"))

    def rename(self):
        """옮겨지거나 이름만 바뀐 클래스를 명세·손 코드에서 새 이름으로."""
        classes, moved, renamed = mcup.match_classes(mcup.vanilla(self.old), mcup.vanilla(self.new))
        pairs = {**moved, **renamed}
        forms = {}
        for a, b in pairs.items():
            for sep in ("/", "."):
                forms[a.replace("/", sep)] = b.replace("/", sep)
        if not forms:
            return
        pattern = re.compile("(?<![\\w$./])L?(" + "|".join(re.escape(k) for k in sorted(forms, key=len, reverse=True)) + r")(?![\w$])")

        def sub(m):
            return m[0][:-len(m[1])] + forms[m[1]]

        roots = [self.path(SPEC), self.path("furnace-compat-paper/src/shims"), self.path("furnace-compat-paper/src/main/java")]
        for root in roots:
            for d, _, files in os.walk(root):
                for name in files:
                    if not name.endswith((".spec", ".ports", ".links", ".java", ".txt")):
                        continue
                    p = os.path.join(d, name)
                    text = read(p)
                    out, n = pattern.subn(sub, text)
                    # 가져오기로 쓰던 단순 이름도 같이 바꾼다
                    for a, b in renamed.items():
                        short_a, short_b = mcup.short(a), mcup.short(b)
                        if short_a != short_b and "$" not in short_a and f"import {b.replace('/', '.')};" in out:
                            out, k = re.subn(rf"(?<![\w$.]){re.escape(short_a)}(?![\w$])", short_b, out)
                            n += k
                    if n:
                        write(p, out)
                        self.counts["이름 자동 바꿈"] += n

    # ───── gradle ─────

    def gradle(self, name, *tasks):
        log = os.path.join(self.report, name + ".log")
        cmd = ["./gradlew", "-PskipOracle=true", "--console=plain", *self.gradle_args, *tasks]
        with open(log, "w", encoding="utf-8") as f:
            code = subprocess.run(cmd, cwd=self.tree, stdout=f, stderr=subprocess.STDOUT).returncode
        return code, read(log)

    def kinds(self):
        """종류 표. 추출기가 (EntityType, Level) 생성자 없는 엔티티에서 멈추므로 임시 트리에서만 건너뛰게 고친다."""
        src = self.path("tools/vanilla-extract/src/main/resources/exporters/furnacetools/ExportKindClasses.java")
        text = read(src)
        line = "c.getDeclaredConstructor(EntityType.class, net.minecraft.world.level.Level.class);"
        if line in text and "hasEntityConstructor(c)" not in text:
            write(src, re.sub(re.escape(line) + r"[^\n]*", "try { " + line + " } catch (NoSuchMethodException x) "
                              '{ System.out.println("NOCTOR " + c.getName()); continue; }', text))
        table = self.path(SPEC, f"kind-classes-{self.new}.txt")
        backup = read(table)
        os.remove(table)
        code, log = self.gradle("kinds", ":vanilla-extract:run", f"-Pmc={self.new}", "-Pmode=install", "-Ptools=kind-classes")
        self.counts["(EntityType, Level) 생성자가 없는 엔티티 클래스"] = len(set(re.findall(r"(?:NOCTOR|no \(EntityType, Level\) constructor: \S+) (\S+)", log)))
        if code or not os.path.isfile(table):
            write(table, backup)
            self.problems.append(("kinds", "-", 0, "종류 표 추출 실패 — 지금 판 표를 그대로 씀"))

    def packets(self):
        """패킷 스키마·번호표에서 새 판에 없는 패킷을 뺀다. 상태 폴더가 바뀐 것(1.20.1 에는 common 이 없다)은 옮긴다.
        필드 모양은 지금 판 그대로라 패킷 shim 의 내용은 믿을 수 없다 — 나머지 단계를 끝까지 돌리려는 임시 처리다."""
        with gzip.open(os.path.join(mcup.CACHE, self.new, "sig-table.tsv.gz"), "rt", encoding="utf-8") as f:
            classes = {r[2] for r in (l.split("\t") for l in f) if r[0] == "C"}
        base = "net/minecraft/network/protocol/"
        for schema in glob.glob(self.path("furnace-api/src/main/resources/org/domi/furnace/api/packet/schema", "protocol-*.schema")):
            gone = set()                                   # 뺀 바깥 타입의 단순 이름 — 그 타입을 쓰는 필드 줄도 뺀다
            head, blocks, state = [], [], None             # 상태마다 [(머리 단어들, 줄들)]
            for line in read(schema).split("\n"):
                if line.startswith("state "):
                    state = line.split()[1]
                elif state is None:
                    words = line.split()
                    if words[:1] != ["type"] or words[1] == "lib" or not words[2].startswith("net.minecraft") \
                            or words[2].split("<")[0].replace(".", "/") in classes:
                        head.append(line)
                    else:
                        gone.add(mcup.short(words[2].split("<")[0].replace(".", "/")).split("$")[-1])
                        self.counts["패킷 스키마에서 뺀 바깥 타입"] += 1
                elif line[:1] in (" ", "\t", "#", ""):
                    if blocks and not gone & set(re.findall(r"\w+", line.split("#")[0])):
                        blocks[-1][2].append(line)
                else:
                    blocks.append((state, line.split(), [line]))
            kept, wires, nested = collections.defaultdict(list), set(), []
            for state, words, lines in blocks:
                name = (words[3] if words[0] == "packet" else words[1]).split("<")[0]
                home = next((s for s in (state, "game") if base + s + "/" + name in classes), None)
                if home is None:
                    self.counts["패킷 스키마에서 뺀 묶음"] += 1
                    nested.append(name.replace("$", "."))
                    continue
                kept[home] += lines
                if words[0] == "packet":
                    wires.add((home, words[1], words[2]))
            for home in kept:
                kept[home] = [l for l in kept[home] if l[:1] not in (" ", "\t") or not any(re.search(rf"(?<!\w){re.escape(n)}(?!\w)", l) for n in nested)]
            write(schema, "\n".join(head + [l for s, ls in kept.items() for l in ["state " + s, *ls]]) + "\n")
            ids = schema.replace(".schema", "-ids.txt")
            lines, number = [], collections.Counter()
            for line in read(ids).split("\n"):
                w = line.split()
                key = tuple(w[1:4]) if w[:1] == ["type"] else (*w[4].split(":")[:1], w[2], w[4].split(":")[1]) if w[:1] == ["id"] else None
                if key is None or key in wires:
                    if w[:1] == ["id"]:                      # 번호는 이어져야 읽힌다(값은 뜻이 없다)
                        line = " ".join([*w[:3], str(number[w[1], w[2]]), w[4]])
                        number[w[1], w[2]] += 1
                    lines.append(line)
            write(ids, "\n".join(lines))

    # ───── 거부된 줄 빼기 ─────

    def comment_out(self, path, numbers):
        lines = read(path).split("\n")
        for n in numbers:
            if not lines[n - 1].startswith("#"):
                lines[n - 1] = "# shimtry " + lines[n - 1]
        write(path, "\n".join(lines))

    def spec_files(self):
        return sorted(glob.glob(self.path(SPEC, "*.spec")))

    def drop_class(self, cls, stage, why):
        """그 클래스의 class/ref 줄과 딸린 줄, 종류 표 줄을 뺀다."""
        dotted, found = cls.replace("/", "."), False
        for p in self.spec_files():
            lines, hit, inside = read(p).split("\n"), [], False
            for i, line in enumerate(lines, 1):
                head = re.match(r"(class|ref)\s+(\S+)", line)
                if head:
                    inside = head[2] == dotted
                    if inside:
                        self.problems.append((stage, os.path.relpath(p, self.tree), i, why))
                elif line.strip() and line[:1] not in (" ", "\t", "#"):   # 빈 줄·주석은 블록을 끊지 않는다
                    inside = False
                if inside and line.strip() and not line.startswith("#"):
                    hit.append(i)
                    if not head:
                        self.problems.append((stage, os.path.relpath(p, self.tree), i, "클래스를 빼며 함께 빠진 멤버 줄"))
            if hit:
                self.comment_out(p, hit)
                found = True
        for p in glob.glob(self.path(SPEC, "kind-*.txt")):
            lines = read(p).split("\n")
            hit = [i for i, l in enumerate(lines, 1) if l.split(" ")[-1:] == [dotted] and not l.startswith("#")]
            if hit:
                self.comment_out(p, hit)
                self.counts["종류 표에서 뺀 줄"] += len(hit)
                found = True
        return found

    def fill_enum(self, cls):
        """열거형 상수를 새 판 서명표의 순서대로 다시 적는다(손 인자가 있는 줄은 그 글을 남긴다)."""
        if self.enums is None:
            with gzip.open(os.path.join(mcup.CACHE, self.new, "sig-table-paper-server.tsv.gz"), "rt", encoding="utf-8") as f:
                self.enums = {r[1]: r[2].split(",") for r in (l.rstrip("\n").split("\t") for l in f) if r[0] == "E"}
        order, dotted = self.enums.get(cls), cls.replace("/", ".")
        if not order:
            return False
        for p in self.spec_files():
            lines = read(p).split("\n")
            for i, line in enumerate(lines):
                if not re.match(r"class\s+" + re.escape(dotted) + r"(?!\S)", line):
                    continue
                old = {}
                for j in range(i + 1, len(lines)):
                    if lines[j].strip() and lines[j][:1] not in (" ", "\t", "#"):
                        break
                    name = re.match(r"\s+([A-Z][A-Z0-9_]*)(?!\S)", lines[j])
                    if name and "->" not in lines[j]:
                        old[name[1]] = j
                if set(order) <= set(old):
                    return False
                new = [lines[old[c]] if c in old else "  " + c for c in order]
                for j in old.values():
                    lines[j] = "# shimtry " + lines[j]
                lines[i + 1:i + 1] = new
                write(p, "\n".join(lines))
                self.counts["열거형 상수 자동 갱신"] += 1
                return True
        return False

    def drop_port(self, links, number, stage, why):
        lines = read(links).split("\n")
        member = lines[number - 1].split(" -> ")[0].strip()
        cls = next((l.split()[1] for l in reversed(lines[:number]) if l.startswith("class ")), None)
        source = self.path(SPEC, f"ports-{self.new}", os.path.basename(links)[:-len(".links")])
        if not cls or not os.path.isfile(source):
            return False
        inside = False
        for i, line in enumerate(read(source).split("\n"), 1):
            if line.startswith("class "):
                inside = line.split()[1] == cls
            elif inside and (line.strip() + " ").startswith((member + " ", member.split("(")[0] + " ")):
                self.comment_out(source, [i])
                self.problems.append((stage, os.path.relpath(source, self.tree), i, why))
                return True
        return False

    def add_class(self, cls):
        p = self.path(SPEC, ADDED)
        text = read(p) if os.path.isfile(p) else ""
        line = "class " + cls.replace("/", ".")
        if line in text.split("\n") or "# shimtry " + line in text.split("\n"):
            return False
        write(p, text + line + "\n")
        self.counts["class 줄 자동 추가"] += 1
        return True

    def prune(self, stage, message):
        """생성기 문제 하나를 처리한다. 바꾼 것이 있으면 True."""
        enum = re.match(r"enum ([\w/$]+) lists", message)
        if enum and self.fill_enum(enum[1]):
            return True
        at = re.match(r"(?:.*/)?([\w.-]+\.(?:spec|links|ports)):(\d+): (.*)", message)
        fragment = re.match(r"(\S+/src/shims/java/(\S+)\.java): (.*)", message)
        if fragment:                              # 손 조각이 새 판 모양과 안 맞는다 — 조각과 class 줄을 뺀다
            if not os.path.isfile(fragment[1]):
                return False
            self.problems.append((stage, os.path.relpath(fragment[1], self.tree), 1, "손 조각의 모양이 새 판과 다름"))
            os.remove(fragment[1])
            self.drop_class(fragment[2], stage, "손 조각의 모양이 새 판과 다름")
            return True
        missing = re.search(r"uses? a type that is not in the shim: ([\w/$]+)", message)
        if missing and self.add_class(missing[1]):
            return True
        if at:
            if at[1].endswith(".ports.links"):   # 만들어진 연결 줄 — 원본 이식 명세의 줄을 뺀다
                return self.drop_port(os.path.join(self.path(PORT_LINKS), at[1]), int(at[2]), stage, kind_of(at[3]))
            paths = glob.glob(self.path(SPEC, "**", at[1]), recursive=True)
            if paths:
                line = read(paths[0]).split("\n")[int(at[2]) - 1]
                if line.startswith("#"):
                    return False
                if re.match(r"(class|ref)\s", line):
                    return self.drop_class(line.split()[1], stage, kind_of(at[3]))
                self.comment_out(paths[0], [int(at[2])])
                self.problems.append((stage, os.path.relpath(paths[0], self.tree), int(at[2]), kind_of(at[3])))
                return True
        owner = re.match(r"(?:class not in the (?:signature tables|shim lock): |stale shim lock \(class not in the spec\): |enum )?"
                         r"((?:net|com|org|io|ca)/[\w/$]+)", message)
        if owner:
            return self.drop_class(owner[1], stage, kind_of(message))
        return False

    def drop_compiled(self, message):
        """전체 껍데기 검사가 지금 판 호환 클래스를 거부하면 그 클래스를 빼고 껍데기로 만들게 한다."""
        slot = re.search(r"bound slot class not in the shell jar: (\S+)", message)
        if slot:                                    # 생성기에 적힌 손잡이 클래스가 새 판에 없다
            src = self.path("furnace-compat-paper/src/shimgen/java/org/domi/furnace/compat/shimgen/BoundCalls.java")
            text = read(src)
            line = f'"{slot[1]}"'
            if line not in text:
                return False
            self.problems.append(("shells", os.path.relpath(src, self.tree), text[:text.index(line)].count("\n") + 1, "손잡이 클래스가 사라짐"))
            write(src, re.sub(re.escape(line) + r",?\s*", "", text).replace('",)', '")').replace('",;', '");'))
            return True
        for name in re.findall(r"(?:net/minecraft|org/bukkit|com/mojang|io/papermc)/[\w/$]+", message):
            top = self.path(CLASSES, name.split("$")[0])
            files = glob.glob(glob.escape(top) + ".class") + glob.glob(glob.escape(top) + "$*.class")
            if files:
                for f in files:
                    os.remove(f)
                self.problems.append(("shells", os.path.relpath(top, self.path(CLASSES)), 0, "지금 판 호환 클래스가 새 판 표와 어긋남"))
                return True
        return False

    def until_clean(self, stage, tasks, header):
        """tasks 를 돌리고, 문제 목록이 나오면 빼고 다시. 통과하면 True."""
        for round_ in range(1, MAX_ROUNDS + 1):
            code, log = self.gradle(f"{stage}-{round_}", *tasks)
            if not code:
                return True
            messages, on = [], False
            for line in log.split("\n"):
                if re.search(header, line):
                    on = True
                elif on and (not line.strip() or line.startswith(("\t", "> ", "FAILURE", "* "))):
                    on = False
                elif on:
                    messages.append(line.strip())
            if stage == "shells" and not messages:
                crash = re.search(r'^Exception in thread "main" (.*(?:\n(?!\s*at ).+)*)', log, re.M)
                if crash and self.drop_compiled(crash[1]):
                    continue
            if not sum([self.prune(stage, m) for m in messages]):
                self.problems.append((stage, "-", 0, f"자동으로 못 넘어감 — report/{stage}-{round_}.log"))
                return False
            print(f"{stage} {round_}회: 문제 {len(messages)}개", flush=True)
        self.problems.append((stage, "-", 0, "반복 한도 초과"))
        return False

    def compile(self):
        script = os.path.join(self.work, "maxerrs.gradle")
        write(script, "allprojects { tasks.withType(JavaCompile).configureEach { options.compilerArgs.addAll(['-Xmaxerrs', '100000']) } }\n")
        code, log = self.gradle("compile", "-I", script, ":furnace-compat-paper:compileJava")
        errors = re.findall(r"^(\S+\.java):(\d+): error: (.*)$", log, re.M)
        for path, line, message in errors:
            self.problems.append(("compile", os.path.relpath(path, self.tree), int(line), java_kind(message)))
        if code and not errors:
            self.problems.append(("compile", "-", 0, "생성 단계에서 멈춤 — report/compile.log"))
        return not code

    def full_shells(self):
        """서명표에서 만드는 전체 껍데기. 지문·기준선은 임시 트리에 새로 쓰고, 호환 계층 클래스는 지금 판 것을 쓴다."""
        shutil.rmtree(self.path(CLASSES), ignore_errors=True)
        shutil.copytree(os.path.join(self.work, "base-classes"), self.path(CLASSES))
        ok = self.until_clean("shells", [":furnace-compat-paper:generateFullShells", "-x", ":furnace-compat-paper:compileJava",
                                           "-PfullShellsFpWrite=true", "-PfullShellsBaselineWrite=true"], r"links: \d+ problem")
        logs = "".join(read(p) for p in glob.glob(os.path.join(self.report, "shells-*.log")))
        summary = re.findall(r"^\[full-shells\] NMS: .*$", logs, re.M)
        if ok and summary:
            write(os.path.join(self.report, "full-shells.txt"), summary[-1] + "\n")
        return ok

    def run(self):
        self.setup()
        self.rename()
        self.kinds()
        self.packets()
        ok = self.until_clean("spec", [":furnace-compat-paper:shimLock", ":furnace-compat-paper:generateNmsShims"],
                              r"cannot resolve the shim spec|shim generation failed")
        compiled = ok and self.compile()
        shells = ok and self.full_shells()
        self.stages = {"잠금·소스 생성": ok, "컴파일": bool(compiled), "전체 껍데기": bool(shells)}
        self.write_report()

    def original(self, stage, name, line):
        """임시 트리의 (파일, 줄)을 저장소의 (파일, 줄)로. 저장소에 없는 것(만든 소스·임시 명세)은 이름을 남기지 않는다."""
        if name == "-":
            return name, 0
        source = name.replace(self.new, self.old)
        here, there = os.path.join(REPO, source), self.path(name)
        if "/build/" in source or name.endswith(ADDED) or not os.path.isfile(here):
            return "(만든 소스·임시 명세)", 0
        if not os.path.isfile(there):               # 뺀 손 조각
            return source, line
        a, b = read(here).split("\n"), [l.removeprefix("# shimtry ") for l in read(there).split("\n")]
        for tag, i1, i2, j1, j2 in difflib.SequenceMatcher(None, a, b, autojunk=False).get_opcodes():
            if j1 <= line - 1 < j2 and tag != "insert":
                return source, min(i1 + line - 1 - j1, i2 - 1) + 1
        return source, 0

    def write_report(self):
        rows = sorted((s, *self.original(s, f, n), k) for s, f, n, k in set(self.problems))
        write(os.path.join(self.report, "problems.tsv"), "stage\tfile\tline\tkind\n" + "".join(f"{s}\t{f}\t{n}\t{k}\n" for s, f, n, k in rows))
        out = [f"{self.old} → {self.new} shim 생성 시험 (커밋 {git('rev-parse', '--short', 'HEAD')})", ""]
        out += [f"- {k}: {'통과' if v else '실패'}" for k, v in self.stages.items()]
        out += [f"- {k}: {v}" for k, v in self.counts.items()]
        by = collections.Counter((s, k) for s, _, _, k in rows)
        out += ["", "못 만드는 것(단계·종류별):"] + [f"- {s} · {k}: {n}" for (s, k), n in sorted(by.items(), key=lambda x: (x[0][0], -x[1]))]
        write(os.path.join(self.report, "summary.md"), "\n".join(out) + "\n")
        print("\n".join(out))


def kind_of(message):
    """생성기 문구 → 종류(새 판의 이름을 남기지 않는다)."""
    for needle, kind in (("does not declare member", "멤버가 사라지거나 서명이 바뀜"), ("class not in the", "클래스가 사라짐"), ("member not in the", "멤버가 사라지거나 서명이 바뀜"),
                         ("line not used", "연결 줄이 쓰이지 않음"), ("static field has no value", "연결 대상 정적 필드에 값이 없음"),
                         ("template", "참조 틀이 새 껍데기와 다름"),
                         ("overloaded name", "같은 이름이 늘어 서술자를 적어야 함"), ("not in the shim", "새 형식이 필요"),
                         ("vanilla constants", "열거형 상수가 바뀜"), ("record", "레코드 모양이 바뀜")):
        if needle in message:
            return kind
    return "그 밖: " + re.sub(r"(?:net|com|org|io|ca)[./][\w./$]+", "…", message)[:80]


def java_kind(message):
    for needle, kind in (("cannot find symbol", "없는 이름을 부름"), ("cannot be applied", "인자가 바뀜"), ("no suitable", "인자가 바뀜"),
                         ("incompatible types", "형식이 바뀜"), ("does not override", "상위에서 사라진 메서드를 덮어씀"),
                         ("is not abstract and does not override", "새 추상 메서드를 안 갖춤"), ("does not exist", "패키지가 없음")):
        if needle in message:
            return kind
    return "그 밖 컴파일 오류"


def main():
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("version")
    p.add_argument("--work")
    p.add_argument("--gradle-arg", action="append", default=[])
    Try(p.parse_args()).run()


if __name__ == "__main__":
    main()
