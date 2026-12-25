// T-263 S1b: 연결 추론 도구(설계 docs/roadmap/link-inferrer-t263-2026-11-23.md 3.1·3.2). 결정적이다 — 같은 입력이면 같은 후보·같은 파일. LLM 을 쓰지 않는다.
//  1) 전체 껍데기를 만들어(FullShells 와 같은 인자) 아직 던지는 몸통인 멤버(@NmsShellMember)를 모은다.
//  2) 그 멤버의 바닐라 몸통(Mojang 이름 jar, 캐시)을 읽어 모양으로 나눈다 — 명령을 복사하지 않고 분류와 값 뽑기(칸 필드·마스크·대상 이름)에만 쓴다(이식 금지, 3.6).
//  3) 후보: G1 관용구(엔티티 데이터 읽기·쓰기·깃발, 블록 상태 속성 읽기·바꾸기 — S4), G3 별칭(같은 사슬 멤버로 인자 그대로 넘김).
//  4) 후보 줄을 연결 파일로 만들어 생성기를 한 번 더 돌려 빌드 검사(이름 규칙·지문·대상 살아 있음·검사 종류)를 통과한 줄만 남긴다.
// 출력은 이름이 들어가므로 build/ 에만 둔다(커밋 안 함): candidates/<영역>.links, rejected.tsv, summary.md(숫자만 — 이것은 문서에 옮겨도 된다).
// 이 도구는 줄을 채택하지 않는다. 채택(정답기·증명)은 S2.
package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.domi.furnace.tools.extract.SigTable;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

public final class LinkInfer {
    static final String SYNCHED = "net/minecraft/network/syncher/SynchedEntityData";
    static final String ACCESSOR_DESC = "Lnet/minecraft/network/syncher/EntityDataAccessor;";
    static final String CANDIDATES = "candidates.links";

    /** 명령 하나(라벨·줄 번호·프레임은 뺀다. 분기 대상은 라벨 번호로). */
    record Insn(int op, String owner, String name, String desc, Object cst, int label) {
        static Insn of(int op) { return new Insn(op, null, null, null, null, -1); }
    }

    /** 바닐라 몸통 하나: 명령들과 라벨 자리(라벨 번호 → 그 라벨 뒤 첫 명령 번호). */
    record Body(List<Insn> insns, Map<Integer, Integer> labels) {}

    /** 껍데기 멤버 하나. */
    record Shell(String owner, String name, String desc, int access) {
        String key() { return owner + "#" + name + desc; }
    }

    /** 후보 줄. */
    record Candidate(Shell m, String target, String check, String via, String kind) {
        String member() { return (Links.visible(m.access()) ? m.name() : Links.fingerprint(m.owner(), m.name())) + m.desc(); }

        String line() { return line("none"); }

        String line(String proof) { return "  " + member() + " -> " + target + " " + check + " via=" + via + " proof=" + proof; }
    }

    final FullShells g;
    final List<Shell> shells = new ArrayList<>();
    final Map<String, Body> bodies = new HashMap<>();
    /**
     * 값이 바뀔 때 엔티티가 반응하는 칸(선언 클래스 + " " + 이름): 바닐라·Paper 의 onSyncedDataUpdated(EntityDataAccessor) 몸통이 읽는 칸 필드 전부.
     * 그 칸에 쓰는 줄은 모양만으로는 같다고 할 수 없다(반응이 Furnace 쪽에도 있어야 한다) — 모양 증명에서 뺀다.
     */
    final Set<String> reactingSlots = new HashSet<>();
    /** Mojang 이름 Paper 서버 jar 의 몸통(T-262 와 같은 원칙: 바닐라와 Paper 가 같은 꼴일 때만 후보). null 이면 대조 안 함(시험용). */
    Map<String, Body> paperBodies;
    /** 분류 → {전체, 공개·보호}. */
    final Map<String, int[]> classes = new TreeMap<>();
    final List<Candidate> candidates = new ArrayList<>();
    /** 생성기 검사 전에 걸러진 후보(칸 값 종류가 멤버 형식과 다름 등) → 이유. */
    final Map<Candidate, String> typeRejected = new LinkedHashMap<>();

    LinkInfer(FullShells g) { this.g = g; }

    /**
     * args: FullShells 와 같은 18개(0~17) + [18] 바닐라 Mojang 이름 서버 jar(캐시 work/server-mojmap.jar)
     * + [19] Mojang 이름 Paper 서버 jar(캐시 work/paper-server-mojmap.jar, tools/compat/sig-tables.sh 가 둔다) + [20] 보고서 폴더
     * + [21](선택) 채택 모드: 연결 파일 폴더 — 모양 증명 줄을 &lt;영역&gt;.auto.links 로 다시 쓴다(adoptLinks).
     */
    public static void main(String[] args) throws IOException {
        String[] fullArgs = java.util.Arrays.copyOf(args, 18);
        Path vanillaJar = Path.of(args[18]);
        Path paperJar = Path.of(args[19]);
        Path out = Path.of(args[20]);
        Path adoptDir = args.length > 21 && !args[21].isBlank() ? Path.of(args[21]) : null;
        for (Path j : List.of(vanillaJar, paperJar)) {
            if (!Files.isRegularFile(j)) throw new IllegalStateException("server jar missing: " + j + " - run tools/compat/sig-tables.sh where the Paper repository is reachable");
        }
        // 채택 모드: 기계가 쓴 줄(*.auto.links)은 빼고 손 줄만으로 찾는다 — 그래야 지난번 채택 줄이 다시 후보로 나와 파일을 통째로 다시 쓸 수 있다
        String[] shellArgs = adoptDir == null ? fullArgs : withoutAutoLinks(fullArgs, out);
        FullShells g = FullShells.prepare(shellArgs);
        Map<String, byte[]> built = g.generate();
        g.mergeFromArgs(shellArgs, built);
        LinkInfer inf = new LinkInfer(g);
        inf.collectShells(built);
        Map<String, String> vanillaAliases = new HashMap<>(), paperAliases = new HashMap<>();
        try (ZipFile jar = new ZipFile(vanillaJar.toFile())) {
            inf.readBodies(jar, inf.bodies);
            inf.readReactions(jar);
            readPropertyAliases(jar, vanillaAliases);
        }
        inf.paperBodies = new HashMap<>();
        try (ZipFile jar = new ZipFile(paperJar.toFile())) {
            inf.readBodies(jar, inf.paperBodies);
            inf.readReactions(jar);
            readPropertyAliases(jar, paperAliases);
        }
        // 두 jar 가 같은 값으로 정한 별칭만
        vanillaAliases.forEach((k, v) -> {
            if (v.equals(paperAliases.get(k))) inf.propertyAliases.put(k, v);
        });
        inf.classify();
        // 생성기로 검사: 어긴 줄은 빼고 다시(빠진 줄 때문에 다른 줄이 달라지지 않으므로 보통 한 번이면 된다)
        List<Candidate> ok = new ArrayList<>(inf.candidates);
        Map<Candidate, String> rejected = new LinkedHashMap<>(inf.typeRejected);
        ok.removeAll(inf.typeRejected.keySet());
        // 빈 결과가 나올 때까지(매번 하나 이상 빠지므로 끝난다) — 검사하지 않은 줄이 통과로 남지 않게
        while (!ok.isEmpty()) {
            Map<Candidate, String> bad = verify(shellArgs, ok);
            if (bad.isEmpty()) break;
            rejected.putAll(bad);
            ok.removeAll(bad.keySet());
        }
        List<String[]> areas = readAreas(shellArgs.length > 11 && !shellArgs[11].equals("-") ? Path.of(shellArgs[11]) : null);
        write(out, inf, ok, rejected, areas);
        try (ZipFile jar = new ZipFile(paperJar.toFile())) {   // 보고서만(채택 없음) — 정답기 순서를 정하려고 센다
            LinkG2Census g2 = new LinkG2Census(inf, jar);
            g2.run();
            g2.write(out);
        }
        // G4 서버 이식 짝(작업 목록, 연결 없음) — 서버 소스·클래스 폴더가 주어졌을 때만
        String g4Src = System.getProperty("furnace.g4.serverSrc"), g4Classes = System.getProperty("furnace.g4.serverClasses");
        if (g4Src != null && g4Classes != null) {
            try (ZipFile jar = new ZipFile(vanillaJar.toFile())) {
                LinkG4Ports g4 = new LinkG4Ports(inf, jar, Path.of(g4Src), Path.of(g4Classes), areas);
                g4.run();
                g4.write(out);
                // 짝 카드(클래스 하나에 파일 하나) — 받는 틀 목록(.ports 폴더)과 nmsShimAudit .tsv(호출 수)는 선택
                String ports = System.getProperty("furnace.cards.portsDir"), calls = System.getProperty("furnace.cards.calls");
                LinkG4Cards cards = new LinkG4Cards(g4, jar, ports == null ? null : Path.of(ports), calls == null ? null : Path.of(calls));
                cards.run();
                cards.write(out);
            }
        }
        if (adoptDir != null) {
            int n = adopt(adoptDir, ok, areas);
            // 손 줄 + 새 기계 줄 전부로 생성기 검사를 한 번 더(빌드와 같은 길)
            FullShells check = FullShells.prepare(fullArgs);
            Map<String, byte[]> all = check.generate();
            check.checkLinks(check.mergeFromArgs(fullArgs, all));
            System.out.println("[link-infer] adopted " + n + " lines (proof=shape) -> " + adoptDir);
        }
        System.out.println("[link-infer] " + inf.shells.size() + " shell methods, " + inf.bodies.size() + " with a vanilla body; "
                + inf.candidates.size() + " candidates, " + ok.size() + " pass the build checks, " + rejected.size() + " rejected -> " + out);
    }

    // ───────────────────────── 1) 껍데기 멤버 ─────────────────────────

    void collectShells(Map<String, byte[]> built) {
        for (Map.Entry<String, byte[]> e : new TreeMap<>(built).entrySet()) {
            String owner = e.getKey();
            new ClassReader(e.getValue()).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public AnnotationVisitor visitAnnotation(String d, boolean visible) {
                            if (d.equals(FullShells.SHELL_MEMBER)) shells.add(new Shell(owner, name, desc, paperAccess(owner, name, desc, access)));
                            return null;
                        }
                    };
                }
            }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
    }

    /** 이름 규칙은 Paper 서명표의 접근 값으로 본다(껍데기가 바꾼 접근이 아니라). */
    private int paperAccess(String owner, String name, String desc, int fallback) {
        for (SigTable.Member m : g.table(owner).members(owner)) if (m.kind() == 'M' && m.name().equals(name) && m.desc().equals(desc)) return m.access();
        return fallback;
    }

    // ───────────────────────── 2) 바닐라 몸통 ─────────────────────────

    void readBodies(ZipFile jar, Map<String, Body> into) throws IOException {
        Map<String, Set<String>> want = new TreeMap<>();
        for (Shell s : shells) want.computeIfAbsent(s.owner(), k -> new HashSet<>()).add(s.name() + s.desc());
        for (Map.Entry<String, Set<String>> e : want.entrySet()) {
            ZipEntry ze = jar.getEntry(e.getKey() + ".class");
            if (ze == null) continue;   // Paper·CraftBukkit 클래스는 바닐라 jar 에 없다
            byte[] b;
            try (InputStream in = jar.getInputStream(ze)) {
                b = in.readAllBytes();
            }
            String owner = e.getKey();
            Set<String> keys = e.getValue();
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    if (!keys.contains(name + desc) || (access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) return null;
                    return recorder(owner + "#" + name + desc, into);
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
    }

    /** 블록 속성 정적 필드 별칭: "선언 클래스 이름" → "다른 클래스 이름"(둘 다 jar 안 이름). */
    final Map<String, String> propertyAliases = new HashMap<>();

    /**
     * 클래스 초기화가 정적 final 속성 필드에 다른 클래스의 정적 속성 필드를 그대로 넣는 것(바로 앞 명령이 getstatic, 그 필드에 넣는 곳은 한 번)을 모은다.
     * 껍데기에서 블록 클래스의 속성 필드는 아직 값이 없는 것이 많아, 연결 줄은 같은 객체인 원래 필드(BlockStateProperties 등, 손 shim)를 가리킨다.
     */
    static void readPropertyAliases(ZipFile jar, Map<String, String> into) throws IOException {
        for (ZipEntry ze : java.util.Collections.list(jar.entries())) {
            if (!ze.getName().startsWith("net/minecraft/") || !ze.getName().endsWith(".class")) continue;
            byte[] b;
            try (InputStream in = jar.getInputStream(ze)) {
                b = in.readAllBytes();
            }
            String cls = ze.getName().substring(0, ze.getName().length() - 6);
            Set<String> finals = new HashSet<>();
            Map<String, String> found = new HashMap<>();
            Map<String, Integer> puts = new HashMap<>();
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                    int want = Opcodes.ACC_STATIC | Opcodes.ACC_FINAL;
                    if ((access & want) == want && desc.startsWith(PROPERTY_PKG)) finals.add(name);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    if (!name.equals("<clinit>")) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        String[] last;   // 바로 앞 명령이 속성 getstatic 이면 {소유, 이름}

                        @Override
                        public void visitFieldInsn(int op, String o, String n, String d) {
                            if (op == Opcodes.PUTSTATIC && o.equals(cls)) {
                                puts.merge(n, 1, Integer::sum);
                                if (last != null && d.startsWith(PROPERTY_PKG)) found.put(n, last[0] + " " + last[1]);
                            }
                            last = op == Opcodes.GETSTATIC && d.startsWith(PROPERTY_PKG) && !o.equals(cls) ? new String[] {o, n} : null;
                        }

                        @Override public void visitLabel(Label l) { last = null; }   // 분기 합류(X = c ? A : B)는 별칭이 아니다
                        @Override public void visitInsn(int op) { last = null; }
                        @Override public void visitIntInsn(int op, int v) { last = null; }
                        @Override public void visitVarInsn(int op, int v) { last = null; }
                        @Override public void visitTypeInsn(int op, String t) { last = null; }
                        @Override public void visitMethodInsn(int op, String o, String n, String d, boolean itf) { last = null; }
                        @Override public void visitInvokeDynamicInsn(String n, String d, org.objectweb.asm.Handle h, Object... a) { last = null; }
                        @Override public void visitJumpInsn(int op, Label l) { last = null; }
                        @Override public void visitLdcInsn(Object v) { last = null; }
                        @Override public void visitIincInsn(int v, int inc) { last = null; }
                        @Override public void visitTableSwitchInsn(int a, int bb, Label d, Label... ls) { last = null; }
                        @Override public void visitLookupSwitchInsn(Label d, int[] k, Label[] ls) { last = null; }
                        @Override public void visitMultiANewArrayInsn(String d, int n) { last = null; }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            found.forEach((f, src) -> {
                if (finals.contains(f) && puts.get(f) == 1) into.put(cls + " " + f, src);
            });
        }
    }

    static final String ON_SYNCED = "onSyncedDataUpdated";

    /** jar 전체의 onSyncedDataUpdated(EntityDataAccessor) 가 읽는 칸 필드를 reactingSlots 에 더한다(선언 클래스로 푼다). */
    void readReactions(ZipFile jar) throws IOException {
        for (ZipEntry ze : java.util.Collections.list(jar.entries())) {
            if (!ze.getName().startsWith("net/minecraft/") || !ze.getName().endsWith(".class")) continue;
            byte[] b;
            try (InputStream in = jar.getInputStream(ze)) {
                b = in.readAllBytes();
            }
            new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                    if (!name.equals(ON_SYNCED) || !desc.equals("(" + ACCESSOR_DESC + ")V")) return null;
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitFieldInsn(int op, String o, String n, String d) {
                            if (op != Opcodes.GETSTATIC || !d.equals(ACCESSOR_DESC)) return;
                            String[] decl = slotDecl(new Insn(op, o, n, d, null, -1));
                            reactingSlots.add(decl == null ? o + " " + n : decl[0] + " " + decl[1]);
                        }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        }
    }

    boolean reacts(Insn slotGetstatic) {
        String[] d = slotDecl(slotGetstatic);
        return reactingSlots.contains(d == null ? slotGetstatic.owner() + " " + slotGetstatic.name() : d[0] + " " + d[1]);
    }

    private MethodVisitor recorder(String key, Map<String, Body> into) {
        List<Insn> insns = new ArrayList<>();
        Map<Label, Integer> ids = new HashMap<>();
        Map<Integer, Integer> at = new HashMap<>();
        return new MethodVisitor(Opcodes.ASM9) {
            int id(Label l) { return ids.computeIfAbsent(l, k -> ids.size()); }

            @Override public void visitLabel(Label l) { at.put(id(l), insns.size()); }
            @Override public void visitInsn(int op) { insns.add(Insn.of(op)); }
            @Override public void visitIntInsn(int op, int v) { insns.add(new Insn(op, null, null, null, v, -1)); }
            @Override public void visitVarInsn(int op, int v) { insns.add(new Insn(op, null, null, null, v, -1)); }
            @Override public void visitTypeInsn(int op, String t) { insns.add(new Insn(op, t, null, null, null, -1)); }
            @Override public void visitFieldInsn(int op, String o, String n, String d) { insns.add(new Insn(op, o, n, d, null, -1)); }
            @Override public void visitMethodInsn(int op, String o, String n, String d, boolean itf) { insns.add(new Insn(op, o, n, d, null, -1)); }
            @Override public void visitJumpInsn(int op, Label l) { insns.add(new Insn(op, null, null, null, null, id(l))); }
            @Override public void visitLdcInsn(Object v) { insns.add(new Insn(Opcodes.LDC, null, null, null, v, -1)); }
            @Override public void visitIincInsn(int v, int inc) { insns.add(new Insn(Opcodes.IINC, null, null, null, v, -1)); }
            @Override public void visitTableSwitchInsn(int a, int b, Label d, Label... ls) { insns.add(Insn.of(Opcodes.TABLESWITCH)); }
            @Override public void visitLookupSwitchInsn(Label d, int[] k, Label[] ls) { insns.add(Insn.of(Opcodes.LOOKUPSWITCH)); }
            @Override public void visitInvokeDynamicInsn(String n, String d, org.objectweb.asm.Handle h, Object... a) { insns.add(new Insn(Opcodes.INVOKEDYNAMIC, null, n, d, null, -1)); }
            @Override public void visitMultiANewArrayInsn(String d, int n) { insns.add(new Insn(Opcodes.MULTIANEWARRAY, null, null, d, n, -1)); }
            @Override public void visitTryCatchBlock(Label s, Label e, Label h, String t) { insns.add(Insn.of(-2)); }   // try 가 있으면 어느 틀에도 안 맞게

            @Override public void visitEnd() { into.put(key, new Body(List.copyOf(insns), Map.copyOf(at))); }
        };
    }

    // ───────────────────────── 3) 분류·후보 ─────────────────────────

    void classify() {
        for (Shell s : shells) {
            Body b = bodies.get(s.key());
            String kind;
            if (b == null) kind = s.name().equals("<init>") ? "no vanilla body: constructor" : "no vanilla body (Paper/CraftBukkit, abstract or not in vanilla)";
            else kind = shape(s, b);
            int[] c = classes.computeIfAbsent(kind, k -> new int[2]);
            c[0]++;
            if (Links.visible(s.access())) c[1]++;
        }
    }

    private String shape(Shell s, Body b) {
        List<Insn> in = b.insns();
        boolean isStatic = (s.access() & Opcodes.ACC_STATIC) != 0;
        Type ret = Type.getReturnType(s.desc());
        if (s.name().equals("<init>")) return "constructor";
        if (in.size() == 1 && in.get(0).op() == Opcodes.RETURN) return "G0 empty body";
        if (in.size() == 2 && isReturn(in.get(1)) && isConst(in.get(0))) return "G0 constant";
        if (in.size() == 2 && isReturn(in.get(1)) && in.get(0).op() == Opcodes.GETSTATIC) return "G0 static field";
        if (!isStatic && in.size() == 3 && isReturn(in.get(2)) && isAload0(in.get(0)) && in.get(1).op() == Opcodes.GETFIELD) return "field getter (T-262)";
        if (in.size() == 2 && isReturn(in.get(1)) && isLoad(in.get(0)) && !(isAload0(in.get(0)) && !isStatic)) return "G0 return argument";
        String[] ed;
        try {
            ed = entityData(s, b);
        } catch (IndexOutOfBoundsException e) {
            ed = null;   // 몸통이 틀보다 짧다
        }
        if (ed != null) {
            Candidate c = new Candidate(s, ed[0], ed[1], "G1", ed[2]);
            candidates.add(c);
            String bad = paperDiffers(s, ed, this::entityDataOrNull);
            if (bad == null) bad = slotTypeProblem(s, ed[2], in.get(dataRef(in, 0)));
            if (bad == null && ed[2].endsWith("-set") && reacts(in.get(dataRef(in, 0)))) bad = "entity data slot has a reaction (onSyncedDataUpdated) - a write needs a separate check";
            if (bad != null) typeRejected.put(c, bad);
            return "G1 " + ed[2];
        }
        String[] bs;
        try {
            bs = blockG1(s, b);
        } catch (IndexOutOfBoundsException e) {
            bs = null;
        }
        if (bs != null) {
            Candidate c = new Candidate(s, bs[0], bs[1], "G1", bs[2]);
            candidates.add(c);
            String bad = paperDiffers(s, bs, (m, pb) -> {
                try {
                    return blockG1(m, pb);
                } catch (IndexOutOfBoundsException e) {
                    return null;
                }
            });
            if (bad != null) typeRejected.put(c, bad);
            return "G1 " + bs[2];
        }
        String alias = alias(s, b);
        if (alias != null) {
            Candidate c = new Candidate(s, alias, "pure", "G3", "alias");
            candidates.add(c);
            String bad = paperDiffers(s, new String[] {alias}, (m, pb) -> {
                String a = alias(m, pb);
                return a == null ? null : new String[] {a};
            });
            if (bad != null) typeRejected.put(c, bad);
            return "G3 forward to a member of the same chain";
        }
        int n = in.size();
        return n <= 12 ? "other: short body (<=12)" : n <= 40 ? "other: middle body (13-40)" : "other: long body (>40)";
    }

    /** Paper 몸통이 바닐라 몸통과 같은 후보를 내는가 — 다르면 이유(Paper 가 바꾼 멤버는 Paper 쪽이 호환 면이다). */
    private String paperDiffers(Shell s, String[] vanilla, java.util.function.BiFunction<Shell, Body, String[]> classify) {
        if (paperBodies == null) return null;
        Body pb = paperBodies.get(s.key());
        if (pb == null) return "Paper server jar has no body for the member";
        String[] p = classify.apply(s, pb);
        return p != null && java.util.Arrays.equals(vanilla, p) ? null : "Paper body differs from the vanilla body";
    }

    private String[] entityDataOrNull(Shell s, Body b) {
        try {
            return entityData(s, b);
        } catch (IndexOutOfBoundsException e) {
            return null;
        }
    }

    // ── G1 엔티티 데이터 관용구 ──

    /** {대상, 검사, 종류} 또는 null. 받는 쪽 칸 읽기: aload0 + (getfield entityData | getEntityData()). */
    String[] entityData(Shell s, Body b) {
        if ((s.access() & Opcodes.ACC_STATIC) != 0) return null;
        List<Insn> in = b.insns();
        Type ret = Type.getReturnType(s.desc());
        Type[] args = Type.getArgumentTypes(s.desc());
        int i = dataRef(in, 0);
        if (i < 0 || i >= in.size() || in.get(i).op() != Opcodes.GETSTATIC || !ACCESSOR_DESC.equals(in.get(i).desc())) return null;
        String slot = slotValue(in.get(i));
        if (slot == null) return null;
        i++;
        // 읽기: get → [checkcast → [xxxValue]] → 반환 / 깃발: get → checkcast Byte → byteValue → 마스크 → iand → ifeq → 1 → goto → 0 → ireturn
        if (args.length == 0 && isInvoke(in, i, SYNCHED, "get", "(" + ACCESSOR_DESC + ")Ljava/lang/Object;")) {
            i++;
            if (ret.getSort() == Type.BOOLEAN && in.size() == i + 9 && isCast(in, i, "java/lang/Byte") && isInvoke(in, i + 1, "java/lang/Byte", "byteValue", "()B")) {
                Integer mask = intConst(in.get(i + 2));
                if (mask != null && in.get(i + 3).op() == Opcodes.IAND && in.get(i + 4).op() == Opcodes.IFEQ && intConst(in.get(i + 5)) != null && intConst(in.get(i + 5)) == 1
                        && in.get(i + 6).op() == Opcodes.GOTO && intConst(in.get(i + 7)) != null && intConst(in.get(i + 7)) == 0 && in.get(i + 8).op() == Opcodes.IRETURN
                        && b.labels().get(in.get(i + 4).label()) == i + 7 && b.labels().get(in.get(i + 6).label()) == i + 8) {
                    return new String[] {"@idiom(entity-data-flag-get, " + slot + ", " + mask + ")", "read=owner", "entity-data-flag-get"};
                }
                return null;
            }
            if (ret.getSort() == Type.OBJECT && ret.getDescriptor().equals("Ljava/lang/Object;") && in.size() == i + 1 && in.get(i).op() == Opcodes.ARETURN) {
                return new String[] {"@idiom(entity-data-get, " + slot + ")", "read=owner", "entity-data-get"};
            }
            if (ret.getSort() == Type.OBJECT || ret.getSort() == Type.ARRAY) {
                String cast = ret.getSort() == Type.ARRAY ? ret.getDescriptor() : ret.getInternalName();
                if (in.size() == i + 2 && isCast(in, i, cast) && in.get(i + 1).op() == Opcodes.ARETURN) {
                    return new String[] {"@idiom(entity-data-get, " + slot + ")", "read=owner", "entity-data-get"};
                }
                return null;
            }
            if (ret.getSort() != Type.VOID) {
                String box = Links.box(ret);
                if (in.size() == i + 3 && isCast(in, i, box) && isInvoke(in, i + 1, box, ret.getClassName() + "Value", "()" + ret.getDescriptor())
                        && in.get(i + 2).op() == ret.getOpcode(Opcodes.IRETURN)) {
                    return new String[] {"@idiom(entity-data-get, " + slot + ")", "read=owner", "entity-data-get"};
                }
            }
            return null;
        }
        // 쓰기: 인자 하나 → [박싱] → set → return
        if (args.length == 1 && ret.getSort() == Type.VOID) {
            if (i >= in.size() || !isLoadOf(in.get(i), args[0], 1)) return flagSet(s, b, slot);
            i++;
            if (args[0].getSort() != Type.OBJECT && args[0].getSort() != Type.ARRAY) {
                String box = Links.box(args[0]);
                if (!isInvoke(in, i, box, "valueOf", "(" + args[0].getDescriptor() + ")L" + box + ";")) return null;
                i++;
            }
            if (isInvoke(in, i, SYNCHED, "set", "(" + ACCESSOR_DESC + "Ljava/lang/Object;)V") && in.size() == i + 2 && in.get(i + 1).op() == Opcodes.RETURN) {
                return new String[] {"@idiom(entity-data-set, " + slot + ")", "write", "entity-data-set"};
            }
        }
        return null;
    }

    /**
     * 깃발 쓰기(Z)V: b = get(칸) 바이트; if (v) set(칸, (byte)(b | m)) else set(칸, (byte)(b & ~m)); return.
     * 명령 모양이 정확히 이 꼴이고 두 칸·두 마스크가 같을 때만.
     */
    private String[] flagSet(Shell s, Body b, String slot) {
        Type[] args = Type.getArgumentTypes(s.desc());
        if (args[0].getSort() != Type.BOOLEAN) return null;
        List<Insn> in = b.insns();
        int i = dataRef(in, 0) + 1;   // 칸 getstatic 다음
        if (!isInvoke(in, i, SYNCHED, "get", "(" + ACCESSOR_DESC + ")Ljava/lang/Object;") || !isCast(in, i + 1, "java/lang/Byte")
                || !isInvoke(in, i + 2, "java/lang/Byte", "byteValue", "()B") || in.get(i + 3).op() != Opcodes.ISTORE) return null;
        int local = (Integer) in.get(i + 3).cst();
        i += 4;
        if (!isLoadOf(in.get(i), Type.BOOLEAN_TYPE, 1) || in.get(i + 1).op() != Opcodes.IFEQ) return null;
        int elseLabel = in.get(i + 1).label();
        i += 2;
        Integer setMask = setBranch(in, i, slot, local, Opcodes.IOR);
        if (setMask == null) return null;
        i += setBranchLength(in, i);
        if (in.get(i).op() != Opcodes.GOTO) return null;
        int endLabel = in.get(i).label();
        i++;
        if (b.labels().get(elseLabel) == null || b.labels().get(elseLabel) != i) return null;
        Integer clearMask = setBranch(in, i, slot, local, Opcodes.IAND);
        if (clearMask == null || clearMask != ~setMask) return null;
        i += setBranchLength(in, i);
        if (b.labels().get(endLabel) == null || b.labels().get(endLabel) != i || in.size() != i + 1 || in.get(i).op() != Opcodes.RETURN) return null;
        return new String[] {"@idiom(entity-data-flag-set, " + slot + ", " + setMask + ")", "write", "entity-data-flag-set"};
    }

    /** aload0 · 칸참조 · getstatic 같은 칸 · iload b · 마스크 · op · i2b · Byte.valueOf · set — 마스크 또는 null. */
    private Integer setBranch(List<Insn> in, int i, String slot, int local, int op) {
        int j = dataRef(in, i);
        if (j < 0 || j + 7 > in.size() || in.get(j).op() != Opcodes.GETSTATIC || !slot.equals(slotValue(in.get(j)))) return null;
        if (in.get(j + 1).op() != Opcodes.ILOAD || (Integer) in.get(j + 1).cst() != local) return null;
        Integer mask = intConst(in.get(j + 2));
        if (mask == null || in.get(j + 3).op() != op || in.get(j + 4).op() != Opcodes.I2B
                || !isInvoke(in, j + 5, "java/lang/Byte", "valueOf", "(B)Ljava/lang/Byte;")
                || !isInvoke(in, j + 6, SYNCHED, "set", "(" + ACCESSOR_DESC + "Ljava/lang/Object;)V")) return null;
        return mask;
    }

    private int setBranchLength(List<Insn> in, int i) { return dataRef(in, i) - i + 7; }

    /** i 에서 받는 쪽 칸 묶음 참조(aload0 getfield …entityData | aload0 invokevirtual …getEntityData()). 다음 명령 번호, 아니면 -1. */
    private int dataRef(List<Insn> in, int i) {
        if (i + 1 >= in.size() || !isAload0(in.get(i))) return -1;
        Insn r = in.get(i + 1);
        String sd = "L" + SYNCHED + ";";
        if (r.op() == Opcodes.GETFIELD && r.name().equals("entityData") && sd.equals(r.desc())) return i + 2;
        if (r.op() == Opcodes.INVOKEVIRTUAL && r.name().equals("getEntityData") && ("()" + sd).equals(r.desc())) return i + 2;
        return -1;
    }

    // ── G1 블록 상태 관용구(S4) ──

    static final String STATE = "net/minecraft/world/level/block/state/BlockState";
    static final Set<String> STATE_OWNERS = Set.of(STATE, "net/minecraft/world/level/block/state/StateHolder",
            "net/minecraft/world/level/block/state/BlockBehaviour$BlockStateBase");
    static final String PROPERTY_PKG = "Lnet/minecraft/world/level/block/state/properties/";
    static final String GET_VALUE = "(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Comparable;";
    static final String SET_VALUE = "(Lnet/minecraft/world/level/block/state/properties/Property;Ljava/lang/Comparable;)Ljava/lang/Object;";
    static final String CYCLE = "(Lnet/minecraft/world/level/block/state/properties/Property;)Ljava/lang/Object;";

    /**
     * {대상, 검사, 종류} 또는 null. 받은 상태 하나의 속성만 읽거나 바꾸고 다른 인자·받는 쪽은 쓰지 않는 몸통(명령 모양이 정확히 이 꼴):
     * get(속성 읽기 → 반환형 변환), pick-int(참거짓 ? a : b), not(!참거짓), int-lt/eq/ne(정수 속성 비교), set(인자로 바꾸기), set-int(상수로 바꾸기), cycle,
     * tag(상태가 블록 태그 BlockTags.T 에 드는가 — 태그도 받은 상태만으로 정해진다).
     * 상태 인자는 멤버의 유일한 BlockState 인자여야 한다 — 그래야 연결 엔진이 고르는 관용구 겹침의 상태 자리가 그 인자다.
     */
    String[] blockState(Shell s, Body b) {
        List<Insn> in = b.insns();
        boolean isStatic = (s.access() & Opcodes.ACC_STATIC) != 0;
        Type[] args = Type.getArgumentTypes(s.desc());
        Type ret = Type.getReturnType(s.desc());
        int stateArg = -1;
        for (int k = 0; k < args.length; k++) {
            if (!args[k].getDescriptor().equals("L" + STATE + ";")) continue;
            if (stateArg >= 0) return null;
            stateArg = k;
        }
        if (stateArg < 0 || in.size() < 4) return null;
        int stateSlot = slotOf(isStatic, args, stateArg);
        if (!isLoadOf(in.get(0), args[stateArg], stateSlot) || in.get(1).op() != Opcodes.GETSTATIC) return null;
        // 상태 자체의 태그: aload state; getstatic BlockTags.T; is(TagKey); ireturn
        if (in.size() == 4 && isBlockTag(in.get(1)) && isStateCall(in, 2, "is", "(L" + TAG_KEY + ";)Z") && in.get(3).op() == Opcodes.IRETURN) {
            String t = slotValue(in.get(1));
            return t == null ? null : new String[] {"@idiom(block-state-tag, " + t + ")", "pure", "block-state-tag"};
        }
        Insn field = in.get(1);
        if (field.desc() == null || !field.desc().startsWith(PROPERTY_PKG)) return null;
        String prop = propertyValue(field);
        if (prop == null) return null;
        // 속성을 바꾸는 꼴: set(인자) · set-int(상수) · cycle — 모두 checkcast BlockState → areturn 으로 끝난다
        if (ret.getDescriptor().equals("L" + STATE + ";")) {
            int n = in.size();
            if (!isCast(in, n - 2, STATE) || in.get(n - 1).op() != Opcodes.ARETURN) return null;
            if (n == 5 && isStateCall(in, 2, "cycle", CYCLE)) return new String[] {"@idiom(block-state-cycle, " + prop + ")", "pure", "block-state-cycle"};
            if (n == 7 && intConst(in.get(2)) != null && isInvoke(in, 3, "java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;") && isStateCall(in, 4, "setValue", SET_VALUE)) {
                return new String[] {"@idiom(block-state-set-int, " + prop + ", " + intConst(in.get(2)) + ")", "pure", "block-state-set-int"};
            }
            if (args.length == 2) {
                int other = 1 - stateArg;
                if (!isLoadOf(in.get(2), args[other], slotOf(isStatic, args, other))) return null;
                int i = 3;
                if (args[other].getSort() != Type.OBJECT && args[other].getSort() != Type.ARRAY) {
                    String box = Links.box(args[other]);
                    if (!isInvoke(in, i, box, "valueOf", "(" + args[other].getDescriptor() + ")L" + box + ";")) return null;
                    i++;
                }
                if (n == i + 3 && isStateCall(in, i, "setValue", SET_VALUE)) return new String[] {"@idiom(block-state-set, " + prop + ")", "pure", "block-state-set"};
            }
            return null;
        }
        if (!isStateCall(in, 2, "getValue", GET_VALUE)) return null;
        int i = 3;
        // get: [checkcast 박스형 → xxxValue] → 반환 | checkcast 반환형 → areturn
        if (ret.getSort() == Type.OBJECT || ret.getSort() == Type.ARRAY) {
            String cast = ret.getSort() == Type.ARRAY ? ret.getDescriptor() : ret.getInternalName();
            if (in.size() == i + 2 && isCast(in, i, cast) && in.get(i + 1).op() == Opcodes.ARETURN) return new String[] {"@idiom(block-state-get, " + prop + ")", "pure", "block-state-get"};
            return null;
        }
        if (ret.getSort() == Type.VOID) return null;
        String box = Links.box(ret);
        if (in.size() == i + 3 && isCast(in, i, box) && isInvoke(in, i + 1, box, ret.getClassName() + "Value", "()" + ret.getDescriptor())
                && in.get(i + 2).op() == ret.getOpcode(Opcodes.IRETURN)) {
            return new String[] {"@idiom(block-state-get, " + prop + ")", "pure", "block-state-get"};
        }
        // 참거짓 속성: pick-int(? a : b), not
        if (isCast(in, i, "java/lang/Boolean") && isInvoke(in, i + 1, "java/lang/Boolean", "booleanValue", "()Z")) {
            int j = i + 2;
            if (ret.getSort() == Type.INT) {
                Integer[] ab = choice(b, j, Opcodes.IFEQ);
                if (ab != null) return new String[] {"@idiom(block-state-pick-int, " + prop + ", " + ab[0] + ", " + ab[1] + ")", "pure", "block-state-pick-int"};
            }
            if (ret.getSort() == Type.BOOLEAN) {
                Integer[] ab = choice(b, j, Opcodes.IFNE);
                if (ab != null && ab[0] == 1 && ab[1] == 0) return new String[] {"@idiom(block-state-not, " + prop + ")", "pure", "block-state-not"};
            }
            return null;
        }
        // 정수 속성 비교: intValue → [상수 n → if_icmpXX 거짓으로] | [ifXX 거짓으로(n = 0)] → 1 / 0
        if (ret.getSort() == Type.BOOLEAN && isCast(in, i, "java/lang/Integer") && isInvoke(in, i + 1, "java/lang/Integer", "intValue", "()I")) {
            int j = i + 2;
            Integer n = intConst(in.get(j));
            int jump;
            if (n != null) {
                jump = in.get(j + 1).op();
                j++;
            } else {
                n = 0;
                jump = switch (in.get(j).op()) {
                    case Opcodes.IFNE -> Opcodes.IF_ICMPNE;
                    case Opcodes.IFEQ -> Opcodes.IF_ICMPEQ;
                    case Opcodes.IFGE -> Opcodes.IF_ICMPGE;
                    default -> -1;
                };
            }
            String rel = switch (jump) {
                case Opcodes.IF_ICMPGE -> "lt";
                case Opcodes.IF_ICMPNE -> "eq";
                case Opcodes.IF_ICMPEQ -> "ne";
                default -> null;
            };
            if (rel == null) return null;
            Integer[] ab = choice(b, j, in.get(j).op());
            if (ab != null && ab[0] == 1 && ab[1] == 0) return new String[] {"@idiom(block-state-int-" + rel + ", " + prop + ", " + n + ")", "pure", "block-state-int-" + rel};
        }
        return null;
    }

    /**
     * j 에서 "jumpOp L → 상수 a → (goto E → L: 상수 b → E: 반환 | 반환 → L: 상수 b → 반환)"으로 몸통이 끝나면 {a, b}(분기하지 않을 때 a, 분기하면 b).
     * jumpOp 은 j 의 명령과 같아야 한다.
     */
    private static Integer[] choice(Body b, int j, int jumpOp) {
        List<Insn> in = b.insns();
        if (j + 1 >= in.size() || in.get(j).op() != jumpOp) return null;
        int l = in.get(j).label();
        Integer a = intConst(in.get(j + 1));
        if (a == null) return null;
        if (in.size() == j + 5 && in.get(j + 2).op() == Opcodes.GOTO) {
            Integer c = intConst(in.get(j + 3));
            if (c == null || !Integer.valueOf(j + 3).equals(b.labels().get(l)) || !Integer.valueOf(j + 4).equals(b.labels().get(in.get(j + 2).label()))) return null;
            return in.get(j + 4).op() == Opcodes.IRETURN ? new Integer[] {a, c} : null;
        }
        if (in.size() == j + 5 && in.get(j + 2).op() == Opcodes.IRETURN) {
            Integer c = intConst(in.get(j + 3));
            if (c == null || !Integer.valueOf(j + 3).equals(b.labels().get(l)) || in.get(j + 4).op() != Opcodes.IRETURN) return null;
            return new Integer[] {a, c};
        }
        return null;
    }

    /** 블록의 맨 위 클래스(Block 의 상위 — 모양·상태 기본 몸통이 여기 있다). */
    static final String BLOCK_BEHAVIOUR = "net/minecraft/world/level/block/state/BlockBehaviour";

    /**
     * 블록 G1 관용구 꼴을 차례로: 상태 속성 연산 → 모양 표 찾기 → 이웃 블록 읽기 → 상태 정의 짓기. 정적 멤버이거나 블록 클래스의 인스턴스 멤버만 —
     * 정답기(BlockStateOracleTest)가 받는 쪽으로 세울 수 있는 것이 블록뿐이다(메뉴·지형 기능의 인스턴스 멤버는 같은 몸통이어도 증명할 수 없어 잇지 않는다).
     */
    String[] blockG1(Shell s, Body b) {
        if ((s.access() & Opcodes.ACC_STATIC) == 0 && !isBlockClass(s.owner())) return null;
        String[] r = blockState(s, b);
        if (r == null) r = blockShape(s, b);
        if (r == null) r = blockNeighbor(s, b);
        if (r == null) r = stateDefinition(s, b);
        return r;
    }

    static final String VOXEL_SHAPE = "net/minecraft/world/phys/shapes/VoxelShape";
    static final String SHAPES = "net/minecraft/world/phys/shapes/Shapes";

    /**
     * 모양 표 찾기(T-263 BlockGetter 단계): VoxelShape 를 돌려주고 받은 상태(멤버의 유일한 BlockState 인자) 하나만 쓰는 몸통 —
     * <ul>
     * <li>{@code block-shape-map(F, P)}: {@code return (VoxelShape) F.get(state.getValue(P))} — F 는 {@code java.util.Map} 정적 필드
     * <li>{@code block-shape-array(F, P)}: {@code return F[state.getValue(P)]} — F 는 {@code VoxelShape[]} 정적 필드, P 는 정수 속성
     * <li>{@code block-shape-pick(P, A, B)}: {@code return state.getValue(P) ? A : B} — 참거짓 속성, A·B 는 VoxelShape 정적 필드
     * <li>{@code block-shape-empty} · {@code block-shape-full}: {@code return Shapes.empty()} · {@code Shapes.block()} — 같은 객체(상수, 받은 상태는 쓰지 않음)
     * </ul>
     * 필드 값은 칸 필드와 같은 규칙(공개·보호면 이름, 아니면 #지문). 모양 정적 필드는 S5 가 채운 것만 살아 있어 빌드 검사가 나머지를 거른다.
     */
    String[] blockShape(Shell s, Body b) {
        if (!Type.getReturnType(s.desc()).getDescriptor().equals("L" + VOXEL_SHAPE + ";")) return null;
        List<Insn> in = b.insns();
        boolean isStatic = (s.access() & Opcodes.ACC_STATIC) != 0;
        Type[] args = Type.getArgumentTypes(s.desc());
        int stateArg = -1;
        for (int k = 0; k < args.length; k++) {
            if (!args[k].getDescriptor().equals("L" + STATE + ";")) continue;
            if (stateArg >= 0) return null;
            stateArg = k;
        }
        if (stateArg < 0) return null;
        Type stateType = args[stateArg];
        int slot = slotOf(isStatic, args, stateArg);
        int n = in.size();
        // 상수: invokestatic Shapes.empty()|block(); areturn — 같은 객체를 돌려준다
        if (n == 2 && in.get(0).op() == Opcodes.INVOKESTATIC && in.get(1).op() == Opcodes.ARETURN) {
            if (isInvoke(in, 0, SHAPES, "empty", "()L" + VOXEL_SHAPE + ";")) return new String[] {"@idiom(block-shape-empty)", "pure", "block-shape-empty"};
            if (isInvoke(in, 0, SHAPES, "block", "()L" + VOXEL_SHAPE + ";")) return new String[] {"@idiom(block-shape-full)", "pure", "block-shape-full"};
            return null;
        }
        // map: getstatic F Map; aload s; getstatic P; getValue; invokeinterface Map.get; checkcast VoxelShape; areturn
        if (n == 7 && in.get(0).op() == Opcodes.GETSTATIC && "Ljava/util/Map;".equals(in.get(0).desc()) && isLoadOf(in.get(1), stateType, slot)
                && isProperty(in.get(2)) && isStateCall(in, 3, "getValue", GET_VALUE)
                && in.get(4).op() == Opcodes.INVOKEINTERFACE && isInvoke(in, 4, "java/util/Map", "get", "(Ljava/lang/Object;)Ljava/lang/Object;")
                && isCast(in, 5, VOXEL_SHAPE) && in.get(6).op() == Opcodes.ARETURN) {
            String f = slotValue(in.get(0)), p = propertyValue(in.get(2));
            return f == null || p == null ? null : new String[] {"@idiom(block-shape-map, " + f + ", " + p + ")", "pure", "block-shape-map"};
        }
        // array: getstatic F [VoxelShape; aload s; getstatic P; getValue; checkcast Integer; intValue; aaload; areturn
        if (n == 8 && in.get(0).op() == Opcodes.GETSTATIC && ("[L" + VOXEL_SHAPE + ";").equals(in.get(0).desc()) && isLoadOf(in.get(1), stateType, slot)
                && isProperty(in.get(2)) && isStateCall(in, 3, "getValue", GET_VALUE) && isCast(in, 4, "java/lang/Integer")
                && isInvoke(in, 5, "java/lang/Integer", "intValue", "()I") && in.get(6).op() == Opcodes.AALOAD && in.get(7).op() == Opcodes.ARETURN) {
            String f = slotValue(in.get(0)), p = propertyValue(in.get(2));
            return f == null || p == null ? null : new String[] {"@idiom(block-shape-array, " + f + ", " + p + ")", "pure", "block-shape-array"};
        }
        // pick: aload s; getstatic P; getValue; checkcast Boolean; booleanValue; ifeq L; getstatic A;
        //       (goto E; L: getstatic B; E: areturn | areturn; L: getstatic B; areturn)
        if (n == 10 && isLoadOf(in.get(0), stateType, slot) && isProperty(in.get(1)) && isStateCall(in, 2, "getValue", GET_VALUE)
                && isCast(in, 3, "java/lang/Boolean") && isInvoke(in, 4, "java/lang/Boolean", "booleanValue", "()Z") && in.get(5).op() == Opcodes.IFEQ
                && isShapeField(in.get(6)) && isShapeField(in.get(8)) && Integer.valueOf(8).equals(b.labels().get(in.get(5).label()))) {
            boolean viaGoto = in.get(7).op() == Opcodes.GOTO && Integer.valueOf(9).equals(b.labels().get(in.get(7).label())) && in.get(9).op() == Opcodes.ARETURN;
            boolean twoReturns = in.get(7).op() == Opcodes.ARETURN && in.get(9).op() == Opcodes.ARETURN;
            if (!viaGoto && !twoReturns) return null;
            String p = propertyValue(in.get(1)), a = slotValue(in.get(6)), c = slotValue(in.get(8));
            return p == null || a == null || c == null ? null : new String[] {"@idiom(block-shape-pick, " + p + ", " + a + ", " + c + ")", "pure", "block-shape-pick"};
        }
        return null;
    }

    static final String BLOCK_POS = "net/minecraft/core/BlockPos";
    static final String DIRECTION = "net/minecraft/core/Direction";
    static final String FLUID_STATE = "net/minecraft/world/level/material/FluidState";
    /** 이웃 읽기 관용구가 받는 블록 읽기 인자 형식(인터페이스 — 정답기의 중립 지도 Proxy 가 설 수 있는 것만). */
    static final Set<String> GETTERS = Set.of("net/minecraft/world/level/BlockGetter", "net/minecraft/world/level/LevelReader", "net/minecraft/world/level/LevelAccessor");

    /**
     * 이웃 블록 읽기(T-263 가짜 월드 넓히기): boolean 을 돌려주고 블록 읽기 인자(BlockGetter·LevelReader·LevelAccessor 중 하나)·BlockPos 가 하나씩,
     * BlockState 는 하나 또는 없음(그 밖 인자 없음)인 멤버의 몸통이 javac 꼴 그대로 —
     * <ul>
     * <li>{@code block-neighbor-solid(D)} · {@code block-neighbor-air(D)}: {@code level.getBlockState(pos.below()|above()).isSolid()|isAir()}
     * <li>{@code block-neighbor-fluid-empty(D)}: {@code level.getFluidState(pos.below()|above()).isEmpty()}
     * <li>{@code block-back-solid(P)}: {@code level.getBlockState(pos.relative(state.getValue(P).getOpposite())).isSolid()}
     * <li>{@code block-neighbor-tag(D, T)}: {@code level.getBlockState(pos.below()|above()).is(BlockTags.T)}
     * </ul>
     * D 는 {@code below} → {@code Direction.DOWN}, {@code above} → {@code Direction.UP}. 검사는 read=any(넘어온 읽기 인자가 스스로 규칙을 지킨다).
     */
    String[] blockNeighbor(Shell s, Body b) {
        if (!Type.getReturnType(s.desc()).equals(Type.BOOLEAN_TYPE)) return null;
        List<Insn> in = b.insns();
        boolean isStatic = (s.access() & Opcodes.ACC_STATIC) != 0;
        Type[] args = Type.getArgumentTypes(s.desc());
        int g = -1, p = -1, st = -1;
        for (int k = 0; k < args.length; k++) {
            String d = args[k].getSort() == Type.OBJECT ? args[k].getInternalName() : "";
            int[] slotFor = GETTERS.contains(d) ? new int[] {g} : d.equals(BLOCK_POS) ? new int[] {p} : d.equals(STATE) ? new int[] {st} : null;
            if (slotFor == null) return null;   // 다른 인자가 있으면 겹침 꼴이 갈린다
            if (slotFor[0] >= 0) return null;
            if (GETTERS.contains(d)) g = k;
            else if (d.equals(BLOCK_POS)) p = k;
            else st = k;
        }
        if (g < 0 || p < 0 || in.size() < 6) return null;   // 상태 인자는 없어도 된다(뒤쪽 꼴만 상태를 읽는다)
        String getter = args[g].getInternalName();
        if (!isLoadOf(in.get(0), args[g], slotOf(isStatic, args, g)) || !isLoadOf(in.get(1), args[p], slotOf(isStatic, args, p))) return null;
        String stateRead = "(L" + BLOCK_POS + ";)L" + STATE + ";";
        // 뒤쪽: aload level; aload pos; aload state; getstatic P; getValue; checkcast Direction; getOpposite; relative; getBlockState; isSolid; ireturn
        if (in.size() == 11 && st >= 0 && isLoadOf(in.get(2), args[st], slotOf(isStatic, args, st)) && isProperty(in.get(3)) && isStateCall(in, 4, "getValue", GET_VALUE)
                && isCast(in, 5, DIRECTION) && isInvoke(in, 6, DIRECTION, "getOpposite", "()L" + DIRECTION + ";")
                && isInvoke(in, 7, BLOCK_POS, "relative", "(L" + DIRECTION + ";)L" + BLOCK_POS + ";")
                && in.get(8).op() == Opcodes.INVOKEINTERFACE && isInvoke(in, 8, getter, "getBlockState", stateRead)
                && isStateCall(in, 9, "isSolid", "()Z") && in.get(10).op() == Opcodes.IRETURN) {
            String prop = propertyValue(in.get(3));
            return prop == null ? null : new String[] {"@idiom(block-back-solid, " + prop + ")", "read=any", "block-back-solid"};
        }
        String dir = isInvoke(in, 2, BLOCK_POS, "below", "()L" + BLOCK_POS + ";") ? "DOWN" : isInvoke(in, 2, BLOCK_POS, "above", "()L" + BLOCK_POS + ";") ? "UP" : null;
        if (dir == null || in.get(3).op() != Opcodes.INVOKEINTERFACE) return null;
        String d = "net.minecraft.core.Direction." + dir;
        if (isInvoke(in, 3, getter, "getFluidState", "(L" + BLOCK_POS + ";)L" + FLUID_STATE + ";")) {
            if (in.size() == 6 && isInvoke(in, 4, FLUID_STATE, "isEmpty", "()Z") && in.get(5).op() == Opcodes.IRETURN) {
                return new String[] {"@idiom(block-neighbor-fluid-empty, " + d + ")", "read=any", "block-neighbor-fluid-empty"};
            }
            return null;
        }
        if (!isInvoke(in, 3, getter, "getBlockState", stateRead)) return null;
        if (in.size() == 6 && in.get(5).op() == Opcodes.IRETURN) {
            if (isStateCall(in, 4, "isSolid", "()Z")) return new String[] {"@idiom(block-neighbor-solid, " + d + ")", "read=any", "block-neighbor-solid"};
            if (isStateCall(in, 4, "isAir", "()Z")) return new String[] {"@idiom(block-neighbor-air, " + d + ")", "read=any", "block-neighbor-air"};
            return null;
        }
        // 태그: aload level; aload pos; below|above; getBlockState; getstatic BlockTags.T; is(TagKey); ireturn — 정답기 바닐라 쪽은 바닐라 팩 태그를 묶는다
        if (in.size() == 7 && in.get(6).op() == Opcodes.IRETURN && isStateCall(in, 5, "is", "(L" + TAG_KEY + ";)Z") && isBlockTag(in.get(4))) {
            String t = slotValue(in.get(4));
            return t == null ? null : new String[] {"@idiom(block-neighbor-tag, " + d + ", " + t + ")", "read=any", "block-neighbor-tag"};
        }
        return null;
    }

    static final String TAG_KEY = "net/minecraft/tags/TagKey";

    /**
     * 블록 태그 상수 — BlockTags 의 정적 TagKey 필드만(다른 레지스트리 태그·블록 클래스의 태그 필드는 정답기가 견준 태그 목록 밖).
     * 다른 태그 필드를 받게 넓히면 정답기 탐침의 blockTags 되짚기(두 쪽 태그 견주기)도 그 필드까지 넓힌다.
     */
    private static boolean isBlockTag(Insn x) {
        return x.op() == Opcodes.GETSTATIC && "net/minecraft/tags/BlockTags".equals(x.owner()) && ("L" + TAG_KEY + ";").equals(x.desc());
    }

    /** 클래스 사슬에 BlockBehaviour 가 있는가(서명표의 상위 클래스로). */
    private boolean isBlockClass(String c) {
        for (int guard = 0; c != null && guard < 64; guard++) {
            if (c.equals(BLOCK_BEHAVIOUR)) return true;
            SigTable.Cls d = g.decl(c);
            c = d == null ? null : d.superName();
        }
        return false;
    }

    private static boolean isProperty(Insn x) { return x.op() == Opcodes.GETSTATIC && x.desc() != null && x.desc().startsWith(PROPERTY_PKG); }

    private static boolean isShapeField(Insn x) { return x.op() == Opcodes.GETSTATIC && ("L" + VOXEL_SHAPE + ";").equals(x.desc()); }

    static final String BUILDER = "net/minecraft/world/level/block/state/StateDefinition$Builder";
    static final String BUILDER_ADD = "([" + "Lnet/minecraft/world/level/block/state/properties/Property;)L" + BUILDER + ";";
    /** block-state-define 겹침이 받는 속성 수의 끝(NmsBlockStateIdioms 와 같게). */
    static final int DEFINE_MAX = 8;

    /**
     * 상태 정의(T-263): {@code createBlockStateDefinition} 몸통이 {@code builder.add(P1, …, Pn)} 하나뿐인 것 — 인자는 StateDefinition.Builder 하나, void.
     * 명령 꼴: aload1; n; anewarray Property; (dup; i; getstatic P; aastore)*n; invokevirtual Builder.add; pop; return. 속성 값은 블록 상태 관용구와 같은 규칙.
     */
    String[] stateDefinition(Shell s, Body b) {
        // 블록만(정답기가 모든 블록으로 견준다) — 유체의 createFluidStateDefinition 은 같은 꼴이지만 증명 범위 밖
        if ((s.access() & Opcodes.ACC_STATIC) != 0 || !s.name().equals("createBlockStateDefinition") || !s.desc().equals("(L" + BUILDER + ";)V")) return null;
        List<Insn> in = b.insns();
        if (in.size() < 3 + 4 + 3 || !isLoadOf(in.get(0), Type.getObjectType(BUILDER), 1)) return null;
        Integer n = intConst(in.get(1));
        if (n == null || n < 1 || n > DEFINE_MAX || in.size() != 3 + 4 * n + 3) return null;
        Insn arr = in.get(2);
        if (arr.op() != Opcodes.ANEWARRAY || !"net/minecraft/world/level/block/state/properties/Property".equals(arr.owner())) return null;
        StringBuilder vals = new StringBuilder();
        for (int i = 0; i < n; i++) {
            int j = 3 + 4 * i;
            if (in.get(j).op() != Opcodes.DUP || !Integer.valueOf(i).equals(intConst(in.get(j + 1))) || in.get(j + 3).op() != Opcodes.AASTORE) return null;
            Insn f = in.get(j + 2);
            if (f.op() != Opcodes.GETSTATIC || f.desc() == null || !f.desc().startsWith(PROPERTY_PKG)) return null;
            String prop = propertyValue(f);
            if (prop == null) return null;
            vals.append(", ").append(prop);
        }
        int k = 3 + 4 * n;
        if (!isInvoke(in, k, BUILDER, "add", BUILDER_ADD) || in.get(k).op() != Opcodes.INVOKEVIRTUAL || in.get(k + 1).op() != Opcodes.POP || in.get(k + 2).op() != Opcodes.RETURN) return null;
        return new String[] {"@idiom(block-state-define" + vals + ")", "pure", "block-state-define"};
    }

    /**
     * 속성 필드를 연결 줄의 값으로. 선언 클래스의 클래스 초기화가 다른 클래스의 공개 정적 필드를 그대로 넣은 별칭이면(두 jar 가 같게) 그 원래 필드를
     * a.b.C.F 로 — 같은 객체이고, 껍데기의 블록 클래스 필드는 아직 값이 없는 것이 많다. 아니면 칸 필드와 같은 규칙.
     */
    String propertyValue(Insn getstatic) {
        String[] d = slotDecl(getstatic);
        if (d == null) return null;
        String key = d[0] + " " + d[1];
        for (int hop = 0; hop < 4 && propertyAliases.containsKey(key); hop++) key = propertyAliases.get(key);
        if (key.equals(d[0] + " " + d[1])) return slotValue(getstatic);
        int sp = key.indexOf(' ');
        String[] a = slotDecl(new Insn(Opcodes.GETSTATIC, key.substring(0, sp), key.substring(sp + 1), getstatic.desc(), null, -1));
        if (a == null || !a[2].equals("v")) return slotValue(getstatic);
        return a[0].replace('/', '.') + "." + a[1];
    }

    /** 상태 메서드 호출(소유자는 BlockState·StateHolder·BlockStateBase 중 하나 — 바닐라 컴파일러가 고른 참조 클래스). */
    private static boolean isStateCall(List<Insn> in, int i, String name, String desc) {
        if (i < 0 || i >= in.size()) return false;
        Insn x = in.get(i);
        return x.op() == Opcodes.INVOKEVIRTUAL && STATE_OWNERS.contains(x.owner()) && name.equals(x.name()) && desc.equals(x.desc());
    }

    /** 멤버 인자 k 의 지역 변수 자리. */
    private static int slotOf(boolean isStatic, Type[] args, int k) {
        int slot = isStatic ? 0 : 1;
        for (int i = 0; i < k; i++) slot += args[i].getSize();
        return slot;
    }

    /** 칸 정적 필드를 연결 줄의 값으로: 공개·보호면 a.b.C.F, 아니면 #지문(선언 클래스로). 서명표에 없으면 null. */
    String slotValue(Insn getstatic) {
        String[] d = slotDecl(getstatic);
        if (d == null) return null;
        return d[2].equals("v") ? d[0].replace('/', '.') + "." + d[1] : Links.fingerprint(d[0], d[1]);
    }

    /** {선언 클래스, 이름, v(공개·보호)|h}. 바닐라 명령의 소유자는 참조한 클래스 — 실제 선언 클래스는 사슬에서 찾는다. */
    private String[] slotDecl(Insn getstatic) {
        String name = getstatic.name();
        for (String c = getstatic.owner(); c != null; ) {
            for (SigTable.Member m : g.table(c).members(c)) {
                if (m.kind() == 'F' && m.name().equals(name) && (m.access() & Opcodes.ACC_STATIC) != 0) {
                    return new String[] {c, name, Links.visible(m.access()) ? "v" : "h"};
                }
            }
            SigTable.Cls d = g.decl(c);
            c = d == null ? null : d.superName();
        }
        return null;
    }

    static final String SERIALIZERS = "net/minecraft/network/syncher/EntityDataSerializers";

    /**
     * 칸 값 종류 검사(S2): 칸 번호표의 값 종류(A 줄) → Paper 서명표의 EntityDataSerializers 필드 제네릭 인자(값 형식)가
     * 멤버의 반환(읽기)·인자(쓰기) 형식과 같아야 한다. 깃발은 BYTE 칸만. 기본형은 박싱 형식으로, Object 반환은 통과.
     * 모양이 맞아도 다른 칸을 가리키는 몸통(사람이 고친 바닐라 등)을 잡는 값싼 판별 검사다. 문제가 없으면 null.
     */
    String slotTypeProblem(Shell s, String kind, Insn getstatic) {
        String[] d = slotDecl(getstatic);
        String serializer = d == null ? null : g.dataSlots.get(d[0].replace('/', '.') + " " + Links.fingerprint(d[0], d[1]).substring(1));
        if (serializer == null) return "entity data slot missing from the id table";
        String value = serializerValue(serializer);
        if (value == null) return "entity data serializer has no value type";
        if (kind.startsWith("entity-data-flag")) return value.equals("java/lang/Byte") ? null : "entity data flag on a non-byte slot";
        Type t = kind.equals("entity-data-set") ? Type.getArgumentTypes(s.desc())[0] : Type.getReturnType(s.desc());
        if (kind.equals("entity-data-get") && t.getDescriptor().equals("Ljava/lang/Object;")) return null;
        String member = t.getSort() == Type.OBJECT ? t.getInternalName() : t.getSort() == Type.ARRAY ? t.getDescriptor() : Links.box(t);
        if (!member.equals(value)) return "entity data slot value type differs from the member type";
        // 제네릭 값(Optional<글> 과 Optional<UUID> 처럼 지운 꼴이 같은 것): 멤버 서명의 제네릭 형식까지 같아야 한다
        String full = serializerValueSignature(serializer);
        if (full != null && full.indexOf('<') >= 0) {
            String mine = memberTypeSignature(s, kind.equals("entity-data-set"));
            if (!full.equals(mine)) return "entity data slot generic value type differs from the member type";
        }
        return null;
    }

    /** 값 종류의 제네릭 값 형식 서명 전체(예: Ljava/util/Optional&lt;Ljava/util/UUID;&gt;;). */
    String serializerValueSignature(String serializer) {
        for (SigTable.Member m : g.table(SERIALIZERS).members(SERIALIZERS)) {
            if (m.kind() != 'F' || !m.name().equals(serializer) || m.signature() == null) continue;
            int lt = m.signature().indexOf('<');
            if (lt < 0) return null;
            int end = typeEnd(m.signature(), lt + 1);
            return end < 0 ? null : m.signature().substring(lt + 1, end);
        }
        return null;
    }

    /** Paper 서명표의 멤버 제네릭 서명에서 반환(읽기) 또는 첫 인자(쓰기) 형식. 서명이 없으면 서술자 형식. */
    String memberTypeSignature(Shell s, boolean firstArg) {
        String sig = null;
        for (SigTable.Member m : g.table(s.owner()).members(s.owner())) {
            if (m.kind() == 'M' && m.name().equals(s.name()) && m.desc().equals(s.desc())) sig = m.signature();
        }
        if (sig == null) sig = s.desc();
        int open = sig.indexOf('(');
        if (open < 0) return null;
        if (firstArg) {
            int end = typeEnd(sig, open + 1);
            return end < 0 ? null : sig.substring(open + 1, end);
        }
        int close = sig.indexOf(')', open);
        int end = close < 0 ? -1 : typeEnd(sig, close + 1);
        return end < 0 ? null : sig.substring(close + 1, end);
    }

    /** 서명 sig 의 i 에서 시작하는 형식 하나의 끝(다음 글자 번호). 기본형·배열·L…&lt;…&gt;;·T…; 를 안다. 모르면 -1. */
    static int typeEnd(String sig, int i) {
        if (i >= sig.length()) return -1;
        char c = sig.charAt(i);
        if ("ZBCSIJFDV".indexOf(c) >= 0) return i + 1;
        if (c == '[') return typeEnd(sig, i + 1);
        if (c == 'T') {
            int semi = sig.indexOf(';', i);
            return semi < 0 ? -1 : semi + 1;
        }
        if (c == '*') return i + 1;
        if (c == '+' || c == '-') return typeEnd(sig, i + 1);
        if (c != 'L') return -1;
        int depth = 0;
        for (int j = i + 1; j < sig.length(); j++) {
            char d = sig.charAt(j);
            if (d == '<') depth++;
            else if (d == '>') depth--;
            else if (d == ';' && depth == 0) return j + 1;
        }
        return -1;
    }

    /** 값 종류 이름 → 값 형식(지운 내부 이름). EntityDataSerializers 필드 서명 EntityDataSerializer<값> 에서. */
    String serializerValue(String serializer) {
        for (SigTable.Member m : g.table(SERIALIZERS).members(SERIALIZERS)) {
            if (m.kind() != 'F' || !m.name().equals(serializer) || m.signature() == null) continue;
            String sig = m.signature();
            int lt = sig.indexOf('<');
            if (lt < 0 || lt + 1 >= sig.length()) return null;
            char c = sig.charAt(lt + 1);
            if (c == '[') {   // 배열 값: 끝 '>' 앞까지
                return sig.substring(lt + 1, sig.lastIndexOf('>'));
            }
            if (c != 'L') return null;
            int end = lt + 2;
            while (end < sig.length() && sig.charAt(end) != '<' && sig.charAt(end) != ';') end++;
            return sig.substring(lt + 2, end);
        }
        return null;
    }

    // ── G3 별칭 ──

    /** 인자를 그대로 넘겨 같은 사슬의 다른 멤버를 부르고 그 값을 그대로 돌려주는 몸통 → this.대상(공개·보호 평문, 아니면 #지문). */
    String alias(Shell s, Body b) {
        List<Insn> in = b.insns();
        boolean isStatic = (s.access() & Opcodes.ACC_STATIC) != 0;
        Type[] args = Type.getArgumentTypes(s.desc());
        Type ret = Type.getReturnType(s.desc());
        int i = 0;
        if (!isStatic) {
            if (in.isEmpty() || !isAload0(in.get(0))) return null;
            i = 1;
        }
        int slot = isStatic ? 0 : 1;
        for (Type a : args) {
            if (i >= in.size() || !isLoadOf(in.get(i), a, slot)) return null;
            slot += a.getSize();
            i++;
        }
        if (i >= in.size()) return null;
        Insn call = in.get(i);
        boolean ok = isStatic ? call.op() == Opcodes.INVOKESTATIC && call.owner().equals(s.owner())
                : (call.op() == Opcodes.INVOKEVIRTUAL || call.op() == Opcodes.INVOKEINTERFACE) && inChain(s.owner(), call.owner());
        if (!ok || !java.util.Arrays.equals(Type.getArgumentTypes(call.desc()), args)) return null;
        if (call.name().equals(s.name()) && call.desc().equals(s.desc())) return null;
        i++;
        Type cret = Type.getReturnType(call.desc());
        if (ret.getSort() == Type.VOID) {
            if (cret.getSort() != Type.VOID || in.size() != i + 1 || in.get(i).op() != Opcodes.RETURN) return null;
        } else {
            if (!cret.equals(ret)) {
                // 좁히는 checkcast 는 별칭이 아니다(반환형이 같아야 한다 — 생성기는 대입 가능만 받는다)
                return null;
            }
            if (in.size() != i + 1 || in.get(i).op() != ret.getOpcode(Opcodes.IRETURN)) return null;
        }
        // 대상 이름: 선언 클래스의 접근으로
        for (String c : chain(s.owner())) {
            for (SigTable.Member m : g.table(c).members(c)) {
                if (m.kind() == 'M' && m.name().equals(call.name()) && m.desc().equals(call.desc())) {
                    return "this." + (Links.visible(m.access()) ? m.name() : Links.fingerprint(c, m.name()));
                }
            }
        }
        return null;
    }

    private boolean inChain(String cls, String other) { return chain(cls).contains(other); }

    private List<String> chain(String cls) {
        List<String> out = new ArrayList<>();
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>(List.of(cls));
        while (!todo.isEmpty()) {
            String c = todo.poll();
            if (out.contains(c)) continue;
            out.add(c);
            SigTable.Cls d = g.decl(c);
            if (d == null) continue;
            if (d.superName() != null) todo.add(d.superName());
            todo.addAll(d.interfaces());
        }
        return out;
    }

    // ── 명령 도움 ──

    static boolean isAload0(Insn x) { return x.op() == Opcodes.ALOAD && x.cst() instanceof Integer v && v == 0; }

    static boolean isLoad(Insn x) { return x.op() >= Opcodes.ILOAD && x.op() <= Opcodes.ALOAD; }

    static boolean isLoadOf(Insn x, Type t, int slot) { return x.op() == t.getOpcode(Opcodes.ILOAD) && x.cst() instanceof Integer v && v == slot; }

    static boolean isReturn(Insn x) { return x.op() >= Opcodes.IRETURN && x.op() <= Opcodes.ARETURN; }

    static boolean isConst(Insn x) {
        int op = x.op();
        return op >= Opcodes.ACONST_NULL && op <= Opcodes.DCONST_1 || op == Opcodes.BIPUSH || op == Opcodes.SIPUSH || op == Opcodes.LDC;
    }

    static Integer intConst(Insn x) {
        int op = x.op();
        if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) return op - Opcodes.ICONST_0;
        if ((op == Opcodes.BIPUSH || op == Opcodes.SIPUSH) && x.cst() instanceof Integer v) return v;
        if (op == Opcodes.LDC && x.cst() instanceof Integer v) return v;
        return null;
    }

    static boolean isInvoke(List<Insn> in, int i, String owner, String name, String desc) {
        if (i < 0 || i >= in.size()) return false;
        Insn x = in.get(i);
        return (x.op() == Opcodes.INVOKEVIRTUAL || x.op() == Opcodes.INVOKESTATIC || x.op() == Opcodes.INVOKEINTERFACE)
                && owner.equals(x.owner()) && name.equals(x.name()) && desc.equals(x.desc());
    }

    static boolean isCast(List<Insn> in, int i, String type) { return i < in.size() && in.get(i).op() == Opcodes.CHECKCAST && type.equals(in.get(i).owner()); }

    // ───────────────────────── 4) 생성기로 검사 ─────────────────────────

    /** 후보 줄을 연결 파일 하나로 만들어 생성기를 돌리고, 문제가 난 후보와 그 이유. */
    // ───────────────────────── 채택(S2) ─────────────────────────

    static final String AUTO = ".auto.links";

    /**
     * 모양 증명으로 채택하는 갈래: G1 엔티티 데이터·블록 상태·모양 표 찾기 관용구(블록 줄은 fullShellsTest 의 O2 가 모든 상태로 견준다), G3 별칭(바닐라·Paper 몸통이 정확히 "인자 그대로 → 같은 사슬 멤버 가상 호출 → 그대로 반환",
     * 대상은 빌드 검사가 손 shim·JDK·T-262 채움으로 확인 — 결정 2026-11-27-t263-s3-alias-proof).
     */
    static boolean adoptable(Candidate c) {
        return c.via().equals("G1") && (c.kind().startsWith("entity-data-") || c.kind().startsWith("block-state-") || c.kind().startsWith("block-shape-") || c.kind().startsWith("block-neighbor-") || c.kind().equals("block-back-solid")) || c.via().equals("G3") && c.kind().equals("alias");
    }

    /** 영역마다 &lt;영역&gt;.auto.links 를 통째로 다시 쓰고(줄이 없으면 지운다) 채택 줄 수를 돌려준다. 손 줄 파일은 건드리지 않는다. */
    static int adopt(Path dir, List<Candidate> ok, List<String[]> areas) throws IOException {
        Files.createDirectories(dir);
        Map<String, List<Candidate>> byArea = byArea(ok.stream().filter(LinkInfer::adoptable).toList(), areas);
        try (var old = Files.list(dir)) {
            for (Path p : old.filter(x -> x.getFileName().toString().endsWith(AUTO)).toList()) {
                String area = p.getFileName().toString();
                if (!byArea.containsKey(area.substring(0, area.length() - AUTO.length()))) Files.delete(p);
            }
        }
        int n = 0;
        for (Map.Entry<String, List<Candidate>> e : byArea.entrySet()) {
            String head = "# T-263 machine-adopted links (adoptLinks): exact vanilla and Paper body shape (reviewed idiom + slot value type, or a plain forward to a live member). Do not edit -\n"
                    + "# rerun adoptLinks. Hand lines go in " + e.getKey() + ".links; a member with a hand line is never adopted here.\n";
            Files.writeString(dir.resolve(e.getKey() + AUTO), areaFile(dir.getFileName().toString().substring("links-".length()), e.getKey(), e.getValue(), head, "shape"), StandardCharsets.UTF_8);
            n += e.getValue().size();
        }
        return n;
    }

    /** 인자 16(연결 폴더 — 경로 구분자 뒤는 생성한 이식 연결 폴더)의 첫 폴더를 손 줄 파일만 복사한 임시 폴더로 바꾼 인자. */
    static String[] withoutAutoLinks(String[] args, Path work) throws IOException {
        String[] a = args.clone();
        int sep = args[16].indexOf(java.io.File.pathSeparatorChar);
        String first = sep < 0 ? args[16] : args[16].substring(0, sep), rest = sep < 0 ? "" : args[16].substring(sep);
        if (first.isBlank() || first.equals("-") || !Files.isDirectory(Path.of(first))) return a;
        Path tmp = work.resolveSibling(work.getFileName() + "-hand-links");   // 보고서 폴더는 write 가 지우므로 옆에
        if (Files.isDirectory(tmp)) {
            try (var old = Files.list(tmp)) {
                for (Path p : old.toList()) Files.delete(p);
            }
        }
        Files.createDirectories(tmp);
        try (var s = Files.list(Path.of(first))) {
            for (Path p : s.filter(x -> x.toString().endsWith(".links") && !x.toString().endsWith(AUTO)).toList()) Files.copy(p, tmp.resolve(p.getFileName()));
        }
        a[16] = tmp + rest;
        return a;
    }

    static Map<Candidate, String> verify(String[] shellArgs, List<Candidate> cands) throws IOException {
        List<String> text = new ArrayList<>();
        List<List<Candidate>> byLine = new ArrayList<>();   // 줄 번호(1부터) - 1 → 그 줄이 맡은 후보(클래스 줄은 그 클래스의 후보 전부, 머리는 빈 목록)
        text.add(Links.MAGIC + " " + Links.FORMAT + " candidates area=0");
        byLine.add(List.of());
        String cls = null;
        List<Candidate> ofClass = null;
        for (Candidate c : sorted(cands)) {
            if (!c.m().owner().equals(cls)) {
                cls = c.m().owner();
                text.add("class " + cls.replace('/', '.'));
                ofClass = new ArrayList<>();
                byLine.add(ofClass);
            }
            text.add(c.line());
            byLine.add(List.of(c));
            ofClass.add(c);
        }
        FullShells g = FullShells.prepare(shellArgs);
        g.links.parse(CANDIDATES, text);
        Map<String, byte[]> built = g.generate();
        ShellMerge merge = g.mergeFromArgs(shellArgs, built);
        List<String> problems = new ArrayList<>(g.links.problems);
        problems.addAll(g.links.unconsumed(ln -> "already has behaviour or not generated"));
        Map<Candidate, String> bad = new LinkedHashMap<>();
        List<String> other = new ArrayList<>();
        for (String p : problems) {
            if (!p.startsWith(CANDIDATES + ":")) {
                other.add(p);
                continue;
            }
            int a = CANDIDATES.length() + 1, z = p.indexOf(':', a);
            int line = Integer.parseInt(p.substring(a, z));
            List<Candidate> cs = line - 1 < byLine.size() ? byLine.get(line - 1) : List.of();
            // 어느 후보에도 대응하지 않는 문제(머리 등)는 도구 잘못 — 통과로 두지 않고 멈춘다
            if (cs.isEmpty()) throw new IllegalStateException("a candidates-file problem matches no candidate: " + p);
            for (Candidate c : cs) bad.putIfAbsent(c, p.substring(z + 1).trim());
        }
        // -Dfurnace.infer.warnCommitted=true: 서명표가 CI 와 다른 환경(카드만 만들 때)에서 손 줄 불일치를 경고로만 남긴다(기본은 멈춤)
        if (!other.isEmpty() && Boolean.getBoolean("furnace.infer.warnCommitted")) {
            System.out.println("[link-infer] WARNING: " + other.size() + " committed link problems ignored (furnace.infer.warnCommitted)");
        } else if (!other.isEmpty()) throw new IllegalStateException("the committed links have problems - fix them first:\n" + String.join("\n", other));
        if (merge == null) System.out.println("[link-infer] note: merging is off - members of hand shims are not checked");
        return bad;
    }

    static List<Candidate> sorted(List<Candidate> cs) {
        List<Candidate> out = new ArrayList<>(cs);
        out.sort(java.util.Comparator.comparing((Candidate c) -> c.m().owner()).thenComparing(c -> c.m().name() + c.m().desc()));
        return out;
    }

    // ───────────────────────── 출력 ─────────────────────────

    static List<String[]> readAreas(Path areasPath) throws IOException {
        List<String[]> areas = new ArrayList<>();
        if (areasPath != null) {
            for (String l : Files.readAllLines(areasPath, StandardCharsets.UTF_8)) {
                if (l.isBlank() || l.startsWith("#")) continue;
                areas.add(l.split("\t", -1));
            }
        }
        return areas;
    }

    static Map<String, List<Candidate>> byArea(List<Candidate> cs, List<String[]> areas) {
        Map<String, List<Candidate>> out = new TreeMap<>();
        for (Candidate c : sorted(cs)) out.computeIfAbsent(area(areas, c.m().owner()), k -> new ArrayList<>()).add(c);
        return out;
    }

    /** 영역 연결 파일 글: 머리 + 주석 + 클래스별 줄(정렬된 후보). */
    static String areaFile(String version, String area, List<Candidate> cs, String comment, String proof) {
        StringBuilder sb = new StringBuilder(Links.MAGIC + " " + Links.FORMAT + " " + version + " area=" + area.substring(0, area.indexOf('-')) + "\n");
        sb.append(comment);
        String cls = null;
        for (Candidate c : cs) {
            if (!c.m().owner().equals(cls)) {
                cls = c.m().owner();
                sb.append("class ").append(cls.replace('/', '.')).append('\n');
            }
            sb.append(c.line(proof)).append('\n');
        }
        return sb.toString();
    }

    static void write(Path out, LinkInfer inf, List<Candidate> ok, Map<Candidate, String> rejected, List<String[]> areas) throws IOException {
        FullShells.deleteTree(out);
        Files.createDirectories(out.resolve("candidates"));
        for (Map.Entry<String, List<Candidate>> e : byArea(ok, areas).entrySet()) {
            String comment = "# T-263 inferLinks candidates (not adopted - S2 proves and adopts). Names inside: build/ only, never commit this file as is.\n";
            Files.writeString(out.resolve("candidates/" + e.getKey() + ".links"), areaFile(RuntimeShells.MC, e.getKey(), e.getValue(), comment, "none"), StandardCharsets.UTF_8);
        }
        StringBuilder rj = new StringBuilder("member\ttarget\treason\n");
        for (Map.Entry<Candidate, String> e : rejected.entrySet()) {
            rj.append(e.getKey().m().key()).append('\t').append(e.getKey().target()).append('\t').append(e.getValue()).append('\n');
        }
        Files.writeString(out.resolve("rejected.tsv"), rj.toString(), StandardCharsets.UTF_8);
        Files.writeString(out.resolve("summary.md"), summary(inf, ok, rejected, areas), StandardCharsets.UTF_8);
    }

    /** 이유 글에서 이름(클래스·멤버·지문)이 나오기 전까지만 — 요약에 이름을 남기지 않는다. */
    static String reasonKind(String r) {
        int cut = r.length();
        for (String stop : new String[] {":", " net.", " org.", " com.", " io.", " #", " this.", " @", " java."}) {
            int i = r.indexOf(stop);
            if (i >= 0 && i < cut) cut = i;
        }
        return r.substring(0, cut).trim();
    }

    static String area(List<String[]> areas, String cls) {
        String best = "0-other";
        int len = -1;
        for (String[] a : areas) {
            for (String p : a[2].split(",")) if (cls.startsWith(p) && p.length() > len) { len = p.length(); best = a[0] + "-" + a[1]; }
        }
        return best;
    }

    /** 숫자만(이름 없음) — 문서·채팅에 옮겨도 된다. */
    static String summary(LinkInfer inf, List<Candidate> ok, Map<Candidate, String> rejected, List<String[]> areas) {
        StringBuilder sb = new StringBuilder("# T-263 inferLinks summary (numbers only)\n\n");
        sb.append("shell methods: ").append(inf.shells.size()).append(", with a vanilla body: ").append(inf.bodies.size()).append("\n\n");
        sb.append("| shape | all | public/protected |\n|---|---:|---:|\n");
        for (Map.Entry<String, int[]> e : inf.classes.entrySet()) sb.append("| ").append(e.getKey()).append(" | ").append(e.getValue()[0]).append(" | ").append(e.getValue()[1]).append(" |\n");
        Map<String, int[]> kinds = new TreeMap<>();
        for (Candidate c : inf.candidates) kinds.computeIfAbsent(c.kind(), k -> new int[2])[0]++;
        for (Candidate c : ok) kinds.get(c.kind())[1]++;
        sb.append("\n| candidate kind | found | pass the build checks |\n|---|---:|---:|\n");
        for (Map.Entry<String, int[]> e : kinds.entrySet()) sb.append("| ").append(e.getKey()).append(" | ").append(e.getValue()[0]).append(" | ").append(e.getValue()[1]).append(" |\n");
        Map<String, Integer> byArea = new TreeMap<>();
        for (Candidate c : ok) byArea.merge(area(areas, c.m().owner()), 1, Integer::sum);
        sb.append("\n| area | candidates passing |\n|---|---:|\n");
        for (Map.Entry<String, Integer> e : byArea.entrySet()) sb.append("| ").append(e.getKey()).append(" | ").append(e.getValue()).append(" |\n");
        Map<String, Integer> reasons = new TreeMap<>();
        for (String r : rejected.values()) reasons.merge(reasonKind(r), 1, Integer::sum);
        sb.append("\n| rejected because | count |\n|---|---:|\n");
        for (Map.Entry<String, Integer> e : reasons.entrySet()) sb.append("| ").append(e.getKey().replace("|", "/")).append(" | ").append(e.getValue()).append(" |\n");
        return sb.toString();
    }
}
