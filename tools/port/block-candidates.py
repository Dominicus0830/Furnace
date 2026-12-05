#!/usr/bin/env python3
# G4 짝 목록(1-block.md)에서 .ports 줄로 바로 쓸 수 있는 "모양이 맞는" 후보를 골라 초안 줄을 낸다.
# 모양이 맞다 = 인자·반환이 PortSpec 이 다루는 kind 뿐이고 서버 메서드 인자 꼴이 같다. 같은 일을 하는지는 사람이 바닐라 javap 와 서버 몸통을 읽어 확인한다.
# 사용: block-candidates.py <1-block.md> <기존 .ports 폴더> [--min-score 12] [--class 이름조각]
import re, sys, glob, collections

LEVELS = {"Level", "ServerLevel", "LevelAccessor", "LevelReader", "BlockGetter", "WorldGenLevel", "ServerLevelAccessor", "CommonLevelAccessor", "LevelWriter", "SignalGetter", "LevelSimulatedReader"}
NMS = "net/minecraft/"

def split_desc(d):
    m = re.match(r"\((.*)\)(.*)$", d)
    s, out, i = m.group(1), [], 0
    while i < len(s):
        j = i
        while s[j] == "[": j += 1
        j = s.index(";", j) + 1 if s[j] == "L" else j + 1
        out.append(s[i:j]); i = j
    return out, m.group(2)

def nkind(t):
    if t == "V": return "V"
    if len(t) == 1: return "P"
    if t == "Ljava/lang/String;": return "S"
    if not t.startswith("L"): return "?"
    n = t[1:-1]
    if n == NMS + "world/level/block/state/BlockState": return "T"
    if n == NMS + "core/BlockPos": return "O"
    if n == NMS + "util/RandomSource": return "R"
    if n == NMS + "world/level/block/Block": return "B"
    if n.startswith(NMS + "world/level/") and n.split("/")[-1] in LEVELS: return "L"
    if n.startswith(NMS + "server/level/") and n.split("/")[-1] in LEVELS: return "L"
    return "?"

def skind(t):
    if t == "V": return "V"
    if len(t) == 1: return "P"
    if t == "Ljava/lang/String;": return "S"
    n = t[1:-1] if t.startswith("L") else ""
    if n.endswith("server/block/Pos"): return "O"
    if n.endswith("server/block/RandomSource"): return "R"
    if n.endswith("server/block/BlockLevel") or n.endswith("server/block/ChunkLevel"): return "L"
    return "?"

def main():
    args = sys.argv[1:]
    md, ports = args[0], args[1]
    minscore = float(args[args.index("--min-score") + 1]) if "--min-score" in args else 12.0
    frag = args[args.index("--class") + 1] if "--class" in args else ""
    have = set()
    for f in glob.glob(ports + "/*.ports"):
        cls = None
        for ln in open(f, encoding="utf-8"):
            ln = ln.strip()
            if ln.startswith("class "): cls = ln[6:].split("=")[0].strip()
            elif "->" in ln and cls: have.add(cls + "#" + ln.split("->")[0].replace("static ", "").strip())
    rows = []
    sec = ""
    for ln in open(md, encoding="utf-8"):
        if ln.startswith("## "): sec = ln[3:].strip()
        if not ln.startswith("| `") or sec != "Same name": continue
        c = [x.strip() for x in ln.split("|")[1:-1]]
        nm, sv, sc = c[0].strip("`"), c[1].strip("`"), c[2]
        if not re.match(r"^[0-9.]+ \(", sc): continue
        rows.append((nm, sv, float(sc.split()[0])))
    stats = collections.Counter()
    out = collections.defaultdict(list)
    for nm, sv, sc in rows:
        cls, mem = nm.split("#", 1)
        if cls + "#" + mem in have: stats["already"] += 1; continue
        if sc < minscore: stats["lowscore"] += 1; continue
        if frag and frag not in cls: continue
        mname = mem[:mem.index("(")]; d = mem[mem.index("("):]
        pn, rn = split_desc(d)
        scls, smem = sv.split("#", 1)
        sname = smem[:smem.index("(")]; sd = smem[smem.index("("):]
        ps, rs = split_desc(sd)
        nk = [nkind(t) for t in pn]; nr = nkind(rn)
        if "?" in nk or nr not in "VPS" or nr == "?": stats["kind"] += 1; continue
        # 서버 쪽: 상태는 int 로, Block 도 int
        sk = []
        for t in ps: sk.append("T" if t == "I" and False else skind(t))
        # 상태·Block 은 서버에서 int(P) — 개수만 견준다
        norm_n = ["P" if k in "TB" else k for k in nk]
        if norm_n != sk or nr != skind(rs): stats["shape"] += 1; continue
        lv, po = nk.count("L"), nk.count("O")
        if scls.startswith("org.domi.furnace.server.block.entity."): kind = "blockentity"
        elif scls.startswith("org.domi.furnace.server.block.types."): kind = "block"
        else: stats["server-class"] += 1; continue
        static = False  # 정적 여부는 목록에 없음 — 사람이 확인
        if kind == "block": check = "pos" if lv == 1 and po >= 1 else ("pure" if lv == 0 else None)
        else: check = "pos" if lv == 0 else None
        if check is None: stats["check"] += 1; continue
        out[(cls, scls, kind)].append((mname, d, sname, check, sc))
        stats["ok"] += 1
    for (cls, scls, kind), ms in sorted(out.items()):
        print("class %s = %s kind=%s" % (cls.replace("/", "."), scls[len("org.domi.furnace.server."):], kind))
        for mname, d, sname, check, sc in ms:
            print("  %s%s -> %s check=%s  # score %.1f" % (mname, d, sname, check, sc))
    print("# stats:", dict(stats), file=sys.stderr)

main()
