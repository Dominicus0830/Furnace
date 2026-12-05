// 이식 줄 같은꼴 증명(안 E): .ports 멤버 줄마다 Paper 1.21.1(Mojang 이름) 메서드와 서버 메서드의 명령 흐름이 이름 대응표를 거쳐 같은 꼴인지 본다.
// 보수적이다 — 확인 못 하는 명령이 하나라도 있으면 "증명 못 함". 사용:
//   java -cp <asm, asm-tree> PortProof.java <paper-mojmap.jar> <서버 classes 폴더> <ports 폴더> <검사할 줄 목록 파일(파일<TAB>줄)> <결과.tsv>
// 대응표: (1) .ports 머리줄의 클래스 짝, (2) .ports 멤버 줄(NMS 멤버 → 서버 메서드), (3) 다리 형식 짝(아래 BRIDGE — 같은 이름 호출은 다리 인터페이스가 같은 일을 한다고 본다, 가정),
// (4) java/* 는 똑같아야 한다. 필드는 짝지은 클래스 사이에서 이름이 같아야 한다.
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;

public class PortProof {
    static final Map<String, String> BRIDGE = new HashMap<>();
    static {
        String bl = "org/domi/furnace/server/block/BlockLevel";
        for (String l : List.of("net/minecraft/server/level/ServerLevel", "net/minecraft/world/level/Level", "net/minecraft/world/level/LevelReader",
                "net/minecraft/world/level/LevelAccessor", "net/minecraft/world/level/BlockGetter", "net/minecraft/world/level/LevelWriter",
                "net/minecraft/world/level/SignalGetter", "net/minecraft/world/level/LevelHeightAccessor", "net/minecraft/world/level/CollisionGetter"))
            BRIDGE.put(l, bl);
        BRIDGE.put("net/minecraft/core/BlockPos", "org/domi/furnace/server/block/Pos");
        BRIDGE.put("net/minecraft/util/RandomSource", "org/domi/furnace/server/block/RandomSource");
    }
    static final Map<String, String> classMap = new HashMap<>();             // NMS 내부 이름 → 서버 내부 이름
    static final Map<String, String> memberMap = new HashMap<>();            // NMS 소유#이름서술자 → 서버 메서드 이름
    static Set<String> USED = new HashSet<>();                              // 증명 하나가 기댄 다른 이식 줄(대응표 열쇠)

    record Line(String file, String nms, String member, boolean isStatic, String server, String serverMethod, String raw) {}

    public static void main(String[] a) throws Exception {
        ZipFile paper = new ZipFile(a[0]);
        Path serverClasses = Paths.get(a[1]);
        List<Line> all = new ArrayList<>();
        try (var files = Files.list(Paths.get(a[2]))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".ports")).sorted().toList()) all.addAll(parse(p));
        }
        for (Line l : all) memberMap.put(l.nms + "#" + l.member, l.serverMethod);
        Set<String> wanted = new HashSet<>(Files.readAllLines(Paths.get(a[3])));
        // 이번에 검사하는 줄(PR 이 더한 줄)에 기댄 증명은 그 줄도 증명됐을 때만 인정한다(고정점)
        Map<Line, String> why = new LinkedHashMap<>();
        Map<Line, Set<String>> used = new HashMap<>();
        Set<String> newKeys = new HashSet<>();
        for (Line l : all) {
            if (!wanted.contains(l.file + "\t" + l.nms.replace('/', '.') + "\t" + l.raw.strip())) continue;
            newKeys.add(l.nms + "#" + l.member);
            USED = new HashSet<>();
            String w;
            try { w = prove(paper, serverClasses, l); } catch (Exception e) { w = "오류 " + e; }
            why.put(l, w); used.put(l, USED);
        }
        Set<String> ok = new HashSet<>();
        for (boolean changed = true; changed; ) {
            changed = false;
            for (var en : why.entrySet()) {
                Line l = en.getKey(); String key = l.nms + "#" + l.member;
                if (en.getValue() != null || ok.contains(key)) continue;
                if (used.get(l).stream().allMatch(k -> !newKeys.contains(k) || ok.contains(k) || k.equals(key))) { ok.add(key); changed = true; }
            }
        }
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Paths.get(a[4])))) {
            out.println("결과\t파일\t줄\t이유");
            for (var en : why.entrySet()) {
                Line l = en.getKey(); boolean good = ok.contains(l.nms + "#" + l.member);
                String w = en.getValue() != null ? en.getValue() : good ? "" : "증명 안 된 새 줄에 기댐";
                out.println((good ? "증명" : "못함") + "\t" + l.file + "\t" + l.nms.substring(l.nms.lastIndexOf('/') + 1) + " " + l.raw.strip() + "\t" + w);
            }
        }
    }

    static List<Line> parse(Path p) throws IOException {
        List<Line> r = new ArrayList<>();
        String nms = null, server = null;
        for (String raw : Files.readAllLines(p)) {
            String s = raw.strip();
            if (s.isEmpty() || s.startsWith("#")) continue;
            if (s.startsWith("class ")) {
                String[] t = s.split("\\s+");
                nms = t[1].replace('.', '/');
                server = "org/domi/furnace/server/" + t[3].replace('.', '/');
                classMap.put(nms, server);
                continue;
            }
            int arrow = s.indexOf(" -> ");
            if (arrow < 0 || nms == null) continue;
            boolean st = s.startsWith("static ");
            String member = (st ? s.substring(7, arrow) : s.substring(0, arrow)).strip();
            String sm = s.substring(arrow + 4).strip().split("\\s+")[0];
            r.add(new Line(p.getFileName().toString(), nms, member, st, server, sm, raw));
        }
        return r;
    }

    static ClassNode read(InputStream in) throws IOException {
        ClassNode cn = new ClassNode();
        new ClassReader(in.readAllBytes()).accept(cn, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        return cn;
    }

    static String prove(ZipFile paper, Path serverClasses, Line l) throws IOException {
        ZipEntry e = paper.getEntry(l.nms + ".class");
        if (e == null) return "Paper 클래스 없음";
        ClassNode pc;
        try (InputStream in = paper.getInputStream(e)) { pc = read(in); }
        int par = l.member.indexOf('(');
        String vName = l.member.substring(0, par), vDesc = l.member.substring(par);
        MethodNode vm = pc.methods.stream().filter(m -> m.name.equals(vName) && m.desc.equals(vDesc)).findFirst().orElse(null);
        if (vm == null) return "Paper 메서드 없음(상속받은 것)";
        if ((vm.access & Opcodes.ACC_ABSTRACT) != 0) return "Paper 메서드가 추상";
        Path sp = serverClasses.resolve(l.server + ".class");
        if (!Files.exists(sp)) return "서버 클래스 없음";
        ClassNode sc;
        try (InputStream in = Files.newInputStream(sp)) { sc = read(in); }
        int argc = Type.getArgumentTypes(vDesc).length;
        List<MethodNode> cands = sc.methods.stream().filter(m -> m.name.equals(l.serverMethod)
                && Type.getArgumentTypes(m.desc).length == argc && ((m.access & Opcodes.ACC_STATIC) != 0) == l.isStatic).toList();
        if (cands.size() != 1) return "서버 메서드 " + cands.size() + "개(인자 수 " + argc + ")";
        return same(vm, cands.get(0), l);
    }

    // ---------------------------------------------------------------- 같은꼴

    static List<AbstractInsnNode> real(MethodNode m, Map<LabelNode, Integer> labelAt) {
        List<AbstractInsnNode> r = new ArrayList<>();
        List<LabelNode> pending = new ArrayList<>();
        for (AbstractInsnNode i : m.instructions) {
            if (i instanceof LabelNode ln) { pending.add(ln); continue; }
            if (i.getOpcode() < 0) continue;   // 줄 번호·프레임
            for (LabelNode ln : pending) labelAt.put(ln, r.size());
            pending.clear();
            r.add(i);
        }
        for (LabelNode ln : pending) labelAt.put(ln, r.size());
        return r;
    }

    static String same(MethodNode v, MethodNode s, Line l) {
        Map<LabelNode, Integer> lv = new HashMap<>(), ls = new HashMap<>();
        List<AbstractInsnNode> a = real(v, lv), b = real(s, ls);
        if (a.size() != b.size()) return "명령 수 다름 " + a.size() + "/" + b.size();
        if (v.tryCatchBlocks.size() != s.tryCatchBlocks.size()) return "예외 표 다름";
        Map<Integer, Integer> slot = new HashMap<>(), back = new HashMap<>();
        for (int k = 0; k < a.size(); k++) {
            String w = insn(a.get(k), b.get(k), lv, ls, slot, back, l);
            if (w != null) return "#" + k + " " + w;
        }
        return null;
    }

    static int kind(int op) {   // 형식 글자를 지운 분류
        if (op >= Opcodes.ILOAD && op <= Opcodes.ALOAD) return 1000;
        if (op >= Opcodes.ISTORE && op <= Opcodes.ASTORE) return 1001;
        if (op >= Opcodes.IRETURN && op <= Opcodes.ARETURN) return 1002;
        if (op == Opcodes.INVOKEVIRTUAL || op == Opcodes.INVOKEINTERFACE) return 1003;
        return op;
    }

    static String insn(AbstractInsnNode x, AbstractInsnNode y, Map<LabelNode, Integer> lx, Map<LabelNode, Integer> ly,
                       Map<Integer, Integer> slot, Map<Integer, Integer> back, Line l) {
        if (kind(x.getOpcode()) != kind(y.getOpcode())) return "명령 " + Printer(x) + " / " + Printer(y);
        if (x instanceof VarInsnNode p && y instanceof VarInsnNode q) return slot(p.var, q.var, slot, back);
        if (x instanceof IincInsnNode p && y instanceof IincInsnNode q)
            return p.incr != q.incr ? "iinc 값" : slot(p.var, q.var, slot, back);
        if (x instanceof IntInsnNode p && y instanceof IntInsnNode q) return p.operand == q.operand ? null : "상수 " + p.operand + "/" + q.operand;
        if (x instanceof LdcInsnNode p && y instanceof LdcInsnNode q) return Objects.equals(p.cst, q.cst) ? null : "상수 " + p.cst + "/" + q.cst;
        if (x instanceof JumpInsnNode p && y instanceof JumpInsnNode q) return Objects.equals(lx.get(p.label), ly.get(q.label)) ? null : "분기 목표";
        if (x instanceof TypeInsnNode p && y instanceof TypeInsnNode q) return type(p.desc, q.desc) ? null : "형식 " + p.desc + "/" + q.desc;
        if (x instanceof FieldInsnNode p && y instanceof FieldInsnNode q) {
            if (p.owner.startsWith("java/")) return p.owner.equals(q.owner) && p.name.equals(q.name) ? null : "필드 " + p.name;
            return q.owner.equals(classMap.get(p.owner)) && p.name.equals(q.name) ? null : "필드 " + p.owner + "." + p.name + " / " + q.owner + "." + q.name;
        }
        if (x instanceof MethodInsnNode p && y instanceof MethodInsnNode q) return call(p, q);
        if (x instanceof InsnNode) return null;   // 같은 명령(산술·상수 0~5·스택)
        return "확인 못 하는 명령 " + Printer(x);
    }

    static String slot(int x, int y, Map<Integer, Integer> slot, Map<Integer, Integer> back) {
        Integer s = slot.putIfAbsent(x, y), t = back.putIfAbsent(y, x);
        return (s != null && s != y) || (t != null && t != x) ? "지역 변수 칸 " + x + "/" + y : null;
    }

    static boolean type(String vn, String sn) {
        if (vn.startsWith("java/")) return vn.equals(sn);
        return sn.equals(classMap.get(vn)) || sn.equals(BRIDGE.get(vn));
    }

    static String call(MethodInsnNode p, MethodInsnNode q) {
        String vs = p.name + p.desc;
        if (p.owner.startsWith("java/")) return p.owner.equals(q.owner) && p.name.equals(q.name) && p.desc.equals(q.desc) ? null : "부름 " + p.owner + "." + p.name;
        if (Type.getArgumentTypes(p.desc).length != Type.getArgumentTypes(q.desc).length) return "부름 인자 수 " + p.name;
        String mapped = memberMap.get(p.owner + "#" + vs);
        if (mapped != null) {
            String so = classMap.get(p.owner);
            if (q.name.equals(mapped) && q.owner.equals(so)) { USED.add(p.owner + "#" + vs); return null; }
            return "부름 " + p.owner + "." + p.name + " → " + mapped + " 기대, 실제 " + q.owner + "." + q.name;
        }
        if (q.owner.equals(BRIDGE.get(p.owner)) && q.name.equals(p.name)) return null;
        return "대응 없는 부름 " + p.owner + "." + p.name + p.desc + " / " + q.owner + "." + q.name;
    }

    static String Printer(AbstractInsnNode i) {
        int op = i.getOpcode();
        for (java.lang.reflect.Field f : Opcodes.class.getFields())
            try { if (f.getType() == int.class && f.getInt(null) == op && !f.getName().startsWith("ACC_") && !f.getName().startsWith("ASM")
                    && !f.getName().startsWith("V") && !f.getName().startsWith("T_") && !f.getName().startsWith("H_") && !f.getName().startsWith("F_"))
                return f.getName().toLowerCase(); } catch (IllegalAccessException ignored) {}
        return String.valueOf(op);
    }
}
