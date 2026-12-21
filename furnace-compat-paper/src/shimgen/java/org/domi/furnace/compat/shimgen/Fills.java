// T-262: 전체 껍데기의 채우기 계획. 채움 표(바닐라 jar 에서 값만 뽑은 것)와 서명표를 맞대어, 껍데기 클래스마다
// "무엇을 진짜로 채울지"를 정한다. 몸통은 여기서 만들지 않는다(FullShells 가 ASM 으로 쓴다). 채우는 것은 값만으로 정해지는 멤버뿐이다:
// 단순 생성자(상위 호출 + 필드 대입), 단순 읽기, 정적 리터럴, 열거형 상수 인자, 레코드 기본 메서드,
// 짧은 값 몸통(T-263 G0: 빈 void·리터럴·인자(this)·살아 있는 정적 필드 반환). 나머지는 던지는 껍데기로 남는다.
package org.domi.furnace.compat.shimgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.tools.extract.FillTable;
import org.domi.furnace.tools.extract.SigTable;
import org.objectweb.asm.Opcodes;

final class Fills {
    /** 클래스 하나의 채우기. */
    static final class ClassFill {
        /** 채울 생성자(서술자 → 표 줄). */
        final Map<String, FillTable.Ctor> ctors = new LinkedHashMap<>();
        /** 채울 읽기(이름+서술자 → 표 줄). */
        final Map<String, FillTable.Getter> getters = new LinkedHashMap<>();
        /** 정적 리터럴(필드 이름 → 표 줄). */
        final Map<String, FillTable.Static> statics = new LinkedHashMap<>();
        /** 값이 생기는 필드(생성자가 대입하거나 정적 리터럴). */
        final Set<String> liveFields = new HashSet<>();
        /** 열거형 상수(서수 순서). 열거형을 채우지 않으면 null. */
        List<FillTable.EnumConst> enumConsts;
        /** 레코드 기본 메서드 이름. */
        final Set<String> objectMethods = new HashSet<>();
        /** 짧은 값 몸통(이름+서술자 → 표 줄, T-263 G0). */
        final Map<String, FillTable.Method> values = new LinkedHashMap<>();
        /** 모양 정적 필드(필드 이름 → 표 줄, T-263 S5). */
        final Map<String, FillTable.Shape> shapes = new LinkedHashMap<>();

        boolean any() {
            return !ctors.isEmpty() || !getters.isEmpty() || !statics.isEmpty() || enumConsts != null || !objectMethods.isEmpty() || !values.isEmpty()
                    || !shapes.isEmpty();
        }
    }

    final Map<String, ClassFill> byClass = new HashMap<>();
    int ctorCount;
    int getterCount;
    int staticCount;
    int enumCount;
    int enumConstCount;
    int objectMethodCount;
    final Map<Character, Integer> valueCounts = new java.util.TreeMap<>();
    /** 손 shim 에 합치기(T-261)가 더하는 멤버의 짧은 값 몸통(소유자 → 이름+서술자 → 표 줄). 합치기가 실제로 더할 때만 쓰인다. */
    final Map<String, Map<String, FillTable.Method>> mergeValues = new HashMap<>();

    FillTable.Method mergeValue(String owner, String key) {
        Map<String, FillTable.Method> m = mergeValues.get(owner);
        return m == null ? null : m.get(key);
    }

    ClassFill of(String n) { return byClass.get(n); }

    /** T-263 S5: 손 shim 에 합치기가 더할 모양 정적 필드(소유자 → 필드 이름 → 표 줄). */
    final Map<String, Map<String, FillTable.Shape>> mergeShapes = new HashMap<>();
    int shapeCount;
    /** 채우지 않은 모양 정적 필드 수(이유별, 보고용). */
    final Map<String, Integer> shapeSkips = new java.util.TreeMap<>();

    private void shapeSkip(String why, int n) { if (n > 0) shapeSkips.merge(why, n, Integer::sum); }

    private java.util.zip.ZipFile paperJar;
    private boolean paperJarTried;

    /**
     * 모양 격자(2026-12-05): 정적 초기화에서 Shapes.joinUnoptimized 로 만드는 모양 필드. 그 격자는 상자 목록을 합친 꼴과 경계 좌표가 달라
     * (빈 칸이 남는다) 표의 상자로는 바닐라 격자를 못 만든다 — 표로 채우지 않고 몸통 복사의 Paper 정적 조각(같은 해시라 바닐라와 같은 코드)에
     * 맡긴다. 몸통 복사가 꺼졌으면(Paper jar 없음) 빈 집합 — 상자 표로 채운다. 판정은 PUTSTATIC 사이 구간에 그 호출이 있는가.
     */
    private Set<String> unoptimizedJoins(String owner) {
        if (!paperJarTried) {
            paperJarTried = true;
            String jar = System.getProperty(BodyCopies.PAPER_JAR_PROP, "");
            try {
                if (!jar.isEmpty()) paperJar = new java.util.zip.ZipFile(jar);
            } catch (java.io.IOException e) {
                throw new IllegalStateException("cannot read the Paper jar: " + jar, e);
            }
        }
        if (paperJar == null) return Set.of();
        Set<String> out = new HashSet<>();
        try {
            var e = paperJar.getEntry(owner + ".class");
            if (e == null) return Set.of();
            org.objectweb.asm.tree.ClassNode cn = new org.objectweb.asm.tree.ClassNode();
            try (var in = paperJar.getInputStream(e)) {
                new org.objectweb.asm.ClassReader(in.readAllBytes()).accept(cn, org.objectweb.asm.ClassReader.SKIP_DEBUG);
            }
            for (org.objectweb.asm.tree.MethodNode mn : cn.methods) {
                if (!mn.name.equals("<clinit>")) continue;
                boolean seen = false;
                for (var insn : mn.instructions) {
                    if (insn instanceof org.objectweb.asm.tree.MethodInsnNode mi && mi.owner.equals("net/minecraft/world/phys/shapes/Shapes")
                            && mi.name.equals("joinUnoptimized")) seen = true;
                    else if (insn instanceof org.objectweb.asm.tree.FieldInsnNode fi && fi.getOpcode() == Opcodes.PUTSTATIC) {
                        if (seen && fi.owner.equals(owner)) out.add(fi.name);
                        seen = false;
                    }
                }
            }
        } catch (java.io.IOException ex) {
            throw new IllegalStateException("cannot read " + owner + " from the Paper jar", ex);
        }
        return out;
    }

    /** 모양 정적 필드 값(껍데기·손 shim 모두). 없으면 null. */
    FillTable.Shape shape(String owner, String field) {
        ClassFill cf = byClass.get(owner);
        if (cf != null && cf.shapes.containsKey(field)) return cf.shapes.get(field);
        Map<String, FillTable.Shape> m = mergeShapes.get(owner);
        return m == null ? null : m.get(field);
    }

    /**
     * T-263 S5: 모양 정적 필드. 정적 초기화 해시가 바닐라·Paper 에서 같은 클래스(교집합 표에 X 줄이 남은 것)의 NMS 범위 정적 필드 가운데
     * Paper 서명표에 같은 서술자로 있는 것. 지도 열쇠가 열거형이면 그 열거형이 이미 있는 클래스(손·명세 shim)이고 상수가 모두 있어야 한다
     * (껍데기 열거형 상수를 읽다 초기화가 터지면 그 블록 클래스 전체가 죽는다). 값이 읽히지 않으면 멈춘다(추출기·생성기 불일치).
     */
    void planShapes(FullShells g, FillTable ft) {
        Map<String, Set<String>> enumFields = new HashMap<>();
        for (String n : ft.clinitHashOwners()) {
            int all = ft.shapes(n).size();
            if (g.scope.get(n) != FullShells.Scope.NMS || all == 0) {
                shapeSkip("class outside the NMS scope", all);
                continue;
            }
            boolean shell = g.shells.contains(n);
            if (shell ? g.initTraps(n) : !g.existing.has(n)) {
                shapeSkip("class init throws or class missing", all);
                continue;
            }
            if (chainTraps(g, n)) {
                shapeSkip("a supertype's class init throws", all);
                continue;
            }
            Set<String> declared = shell ? Set.of() : existingStaticFields(g, n);   // 손이 이미 가진 필드는 손이 이긴다
            Set<String> unoptimized = unoptimizedJoins(n);
            for (FillTable.Shape x : ft.shapes(n)) {
                if (declared.contains(x.field())) {
                    shapeSkip("the hand shim declares the field", 1);
                    continue;
                }
                if (unoptimized.contains(x.field())) {
                    shapeSkip("built with an unoptimized join - left to the Paper static slice", 1);
                    continue;
                }
                SigTable.Member m = null;
                for (SigTable.Member c : g.table(n).members(n)) if (c.kind() == 'F' && c.name().equals(x.field())) m = c;
                if (m == null || (m.access() & Opcodes.ACC_STATIC) == 0 || !m.desc().equals(x.desc())) {
                    shapeSkip("no such static field in the Paper signature table", 1);
                    continue;
                }
                ShapeValue v = ShapeValue.parse(x.value());
                if (v.keyEnum() != null) {
                    Set<String> have = enumFields.computeIfAbsent(v.keyEnum(), k -> existingStaticFields(g, k));
                    if (!have.containsAll(v.keys())) {
                        shapeSkip("map key enum is not a live class", 1);
                        continue;
                    }
                }
                if (shell) {
                    ClassFill cf = byClass.computeIfAbsent(n, k -> new ClassFill());
                    cf.shapes.put(x.field(), x);
                    cf.liveFields.add(x.field());
                } else {
                    mergeShapes.computeIfAbsent(n, k -> new LinkedHashMap<>()).put(x.field(), x);
                }
            }
        }
    }

    /** 이미 있는 클래스(손·명세 shim)의 정적 필드 이름. 없는 클래스면 빈 집합. */
    private static Set<String> existingStaticFields(FullShells g, String n) {
        Set<String> out = new HashSet<>();
        byte[] b = g.existing.has(n) ? g.existing.bytesOf(n) : null;
        if (b == null) return out;
        new org.objectweb.asm.ClassReader(b).accept(new org.objectweb.asm.ClassVisitor(Opcodes.ASM9) {
            @Override
            public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object v) {
                if ((access & Opcodes.ACC_STATIC) != 0) out.add(name);
                return null;
            }
        }, org.objectweb.asm.ClassReader.SKIP_CODE);
        return out;
    }

    /** 이 클래스의 멤버(이름+서술자 → 접근 값)와 필드(이름 → 서술자, 접근 값). */
    private record Decl(Map<String, Integer> methods, Map<String, String> fieldDescs, Map<String, Integer> fieldAccess) {}

    static Fills plan(FullShells g, FillTable ft) {
        Fills f = new Fills();
        Map<String, Decl> decls = new HashMap<>();
        for (String n : g.shells) {
            Map<String, Integer> ms = new HashMap<>();
            Map<String, String> fd = new HashMap<>();
            Map<String, Integer> fa = new HashMap<>();
            for (SigTable.Member m : g.table(n).members(n)) {
                if (m.kind() == 'M') ms.put(m.name() + m.desc(), m.access());
                else {
                    fd.put(m.name(), m.desc());
                    fa.put(m.name(), m.access());
                }
            }
            decls.put(n, new Decl(ms, fd, fa));
        }
        // 생성자: 상위 생성자가 채워졌거나 Object·Record·Enum 일 때만 — 고정점까지 되풀이
        Set<String> okCtor = new HashSet<>();   // "소유자#서술자"
        Map<String, FillTable.Ctor> cand = new LinkedHashMap<>();
        for (String n : g.shells) {
            if (!decls.containsKey(n) || (g.decl(n).access() & Opcodes.ACC_INTERFACE) != 0) continue;
            for (FillTable.Ctor c : ft.ctors(n)) {
                Decl d = decls.get(n);
                Integer acc = d.methods().get("<init>" + c.desc());
                if (acc == null || (acc & Opcodes.ACC_ABSTRACT) != 0) continue;
                if (!c.superOwner().equals(g.decl(n).superName())) continue;
                if (!stepsFit(c, d)) continue;
                cand.put(n + "#" + c.desc(), c);
            }
        }
        // 고정점: 상위 생성자가 채워져야 채운다. 열거형은 상수를 전부 채울 수 없으면 생성자도 채우지 않는다
        // (상수가 0 인자로 만들어지는데 읽기가 진짜 값처럼 0 을 돌려주면 안 된다) — 그 탈락이 하위 생성자에도 번지므로 되풀이한다.
        Set<String> banned = new HashSet<>();
        while (true) {
            okCtor.clear();
            boolean changed = true;
            while (changed) {
                changed = false;
                for (var e : cand.entrySet()) {
                    if (okCtor.contains(e.getKey()) || banned.contains(e.getKey())) continue;
                    FillTable.Ctor c = e.getValue();
                    String so = c.superOwner();
                    boolean ok = so.equals("java/lang/Object") && c.superDesc().equals("()V")
                            || so.equals("java/lang/Record") && c.superDesc().equals("()V")
                            || so.equals("java/lang/Enum") && c.superDesc().equals("(Ljava/lang/String;I)V")
                            || okCtor.contains(so + "#" + c.superDesc());
                    if (ok) {
                        okCtor.add(e.getKey());
                        changed = true;
                    }
                }
            }
            boolean grew = false;
            for (String n : g.shells) {
                if (!decls.containsKey(n) || !isEnumClass(g, n)) continue;
                boolean hasCtor = false;
                for (String k : okCtor) if (k.startsWith(n + "#")) hasCtor = true;
                if (hasCtor && enumConsts(g, ft, n, okCtor) == null) {
                    for (String k : List.copyOf(okCtor)) if (k.startsWith(n + "#")) grew |= banned.add(k);
                }
            }
            if (!grew) break;
        }
        for (String key : okCtor) {
            FillTable.Ctor c = cand.get(key);
            ClassFill cf = f.byClass.computeIfAbsent(c.owner(), k -> new ClassFill());
            cf.ctors.put(c.desc(), c);
            for (FillTable.Step s : c.steps()) cf.liveFields.add(s.field());
        }
        for (String n : g.shells) {
            Decl d = decls.get(n);
            if (d == null) continue;
            ClassFill cf = f.byClass.get(n);
            boolean enumLike = (g.decl(n).access() & Opcodes.ACC_ENUM) != 0 && (g.decl(n).access() & Opcodes.ACC_INTERFACE) == 0;
            boolean record = (g.decl(n).access() & 0x10000) != 0;
            // 읽기: 필드가 이 클래스의 생성자 대입으로 값이 생길 때만
            if (cf != null) {
                for (FillTable.Getter gt : ft.getters(n)) {
                    Integer acc = d.methods().get(gt.name() + gt.desc());
                    if (acc == null || (acc & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) continue;
                    if (!cf.liveFields.contains(gt.field()) || !gt.fieldDesc().equals(d.fieldDescs().get(gt.field()))) continue;
                    if ((d.fieldAccess().get(gt.field()) & Opcodes.ACC_STATIC) != 0) continue;
                    // 리다이렉트 필드의 읽기는 거울(값 없는 신원)이 아니라 접근자로 가야 한다 — 채우지 않고 몸통 복사가 접근자로 이어 받는다(2026-12-21)
                    if (redirected(g, n, gt.field(), gt.fieldDesc())) continue;
                    cf.getters.put(gt.name() + gt.desc(), gt);
                }
            }
            // 정적 리터럴
            for (FillTable.Static s : ft.statics(n)) {
                Integer acc = d.fieldAccess().get(s.field());
                if (acc == null || (acc & Opcodes.ACC_STATIC) == 0 || !s.desc().equals(d.fieldDescs().get(s.field()))) continue;
                if (g.constant(n, s.field()) != null) continue;   // 이미 ConstantValue
                if (enumLike && (acc & Opcodes.ACC_ENUM) != 0) continue;
                if (cf == null) cf = f.byClass.computeIfAbsent(n, k -> new ClassFill());
                cf.statics.put(s.field(), s);
                cf.liveFields.add(s.field());
            }
            // 레코드 기본 메서드
            if (record) {
                List<String> comps = g.recordComponents(n);
                boolean fieldsOk = true;
                for (String rc : comps) {
                    int k = rc.indexOf(':');
                    if (!rc.substring(k + 1).equals(d.fieldDescs().get(rc.substring(0, k)))) fieldsOk = false;
                }
                if (fieldsOk) {
                    for (String om : ft.objectMethods(n)) {
                        String key = switch (om) {
                            case "toString" -> "toString()Ljava/lang/String;";
                            case "hashCode" -> "hashCode()I";
                            default -> "equals(Ljava/lang/Object;)Z";
                        };
                        if (!d.methods().containsKey(key)) continue;
                        // 바깥이 손 shim 이면 그쪽 InnerClasses 에 안쪽이 없어 단순 이름이 달라진다 — toString 은 채우지 않는다(바닐라와 다른 글자를 만들지 않는다)
                        if (om.equals("toString") && n.indexOf('$') > 0 && g.existing.has(n.substring(0, n.lastIndexOf('$')))) continue;
                        if (cf == null) cf = f.byClass.computeIfAbsent(n, k -> new ClassFill());
                        cf.objectMethods.add(om);
                    }
                }
            }
            // 열거형: 상수를 전부 같은 서수·이름으로 알고, 인자가 전부 리터럴이고, 쓰는 생성자가 전부 채워질 때만(위 고정점이 이미 걸렀다)
            if (enumLike && cf != null) {
                Set<String> have = new HashSet<>();
                for (String dsc : cf.ctors.keySet()) have.add(n + "#" + dsc);
                cf.enumConsts = enumConsts(g, ft, n, have);
            }
        }
        // 짧은 값 몸통(G0): K·E·A 는 여기서, R 은 정적 필드가 살아 있는지 알아야 하므로 planStaticReads(채우기 계획이 선 뒤)
        for (String n : g.shells) {
            Decl d = decls.get(n);
            if (d == null) continue;
            for (FillTable.Method vm : ft.methods(n)) {
                if (vm.kind() == 'R' || !methodFits(vm, d)) continue;
                f.byClass.computeIfAbsent(n, k -> new ClassFill()).values.put(vm.name() + vm.desc(), vm);
            }
        }
        f.planShapes(g, ft);
        f.byClass.values().removeIf(c -> !c.any());
        f.recount();
        return f;
    }

    /** 표 줄의 멤버가 이 클래스에 같은 정적 여부로, 추상이 아니게 있나. */
    private static boolean methodFits(FillTable.Method vm, Decl d) {
        Integer acc = d.methods().get(vm.name() + vm.desc());
        return acc != null && (acc & Opcodes.ACC_ABSTRACT) == 0 && ((acc & Opcodes.ACC_STATIC) != 0) == vm.isStatic();
    }

    /**
     * 정적 필드 반환(R): 그 필드가 살아 있을 때만(손 shim·상수·T-262 정적 리터럴·열거형 상수·칸 필드 — 연결기 세계의 판정).
     * 아니면 null 을 돌려주게 되므로 채우지 않는다. g.fills 가 이미 이 계획이어야 한다.
     */
    void planStaticReads(FullShells g, FillTable ft) {
        LinkWorld w = new LinkWorld(g);
        // 손 shim(NMS 범위): 합치기가 더할 멤버 몫 — K·E·A·R 모두 여기서(손 shim 의 정적 필드는 연결기 세계가 바이트에서 본다)
        for (Map.Entry<String, FullShells.Scope> e : g.scope.entrySet()) {
            String n = e.getKey();
            if (e.getValue() != FullShells.Scope.NMS || g.shells.contains(n) || !g.existing.has(n) || ft.methods(n).isEmpty()) continue;
            Map<String, Integer> ms = new HashMap<>();
            for (SigTable.Member m : g.table(n).members(n)) if (m.kind() == 'M') ms.put(m.name() + m.desc(), m.access());
            Decl d = new Decl(ms, Map.of(), Map.of());
            for (FillTable.Method vm : ft.methods(n)) {
                if (!methodFits(vm, d) || vm.kind() == 'R' && !liveField(w, vm)) continue;
                mergeValues.computeIfAbsent(n, k -> new HashMap<>()).put(vm.name() + vm.desc(), vm);
            }
        }
        for (String n : g.shells) {
            SigTable.Cls c = g.decl(n);
            if (c == null) continue;
            Map<String, Integer> ms = new HashMap<>();
            for (SigTable.Member m : g.table(n).members(n)) if (m.kind() == 'M') ms.put(m.name() + m.desc(), m.access());
            for (FillTable.Method vm : ft.methods(n)) {
                if (vm.kind() != 'R' || !methodFits(vm, new Decl(ms, Map.of(), Map.of()))) continue;
                if (!liveField(w, vm)) continue;
                byClass.computeIfAbsent(n, k -> new ClassFill()).values.put(vm.name() + vm.desc(), vm);
            }
        }
        // 상위 사슬에 초기화 덫(값 없는 필드가 있는 NMS 밖 껍데기)이 있으면 그 클래스는 초기화되지 않는다 — 닿지 않는 몸통은 채우지 않는다
        for (Map.Entry<String, ClassFill> e : byClass.entrySet()) if (!e.getValue().values.isEmpty() && chainTraps(g, e.getKey())) e.getValue().values.clear();
        mergeValues.keySet().removeIf(n -> chainTraps(g, n));
        byClass.values().removeIf(c -> !c.any());
        recount();
    }

    /** 상위 형식(자신 제외) 가운데 초기화 덫인 껍데기가 있나. */
    static boolean chainTraps(FullShells g, String n) {
        java.util.ArrayDeque<String> todo = new java.util.ArrayDeque<>();
        Set<String> seen = new HashSet<>();
        SigTable.Cls c0 = g.decl(n);
        if (c0 == null) return false;
        if (c0.superName() != null) todo.add(c0.superName());
        todo.addAll(c0.interfaces());
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            if (g.shells.contains(s) && g.initTraps(s)) return true;
            SigTable.Cls c = g.decl(s);
            if (c == null) continue;
            if (c.superName() != null) todo.add(c.superName());
            todo.addAll(c.interfaces());
        }
        return false;
    }

    private static boolean liveField(LinkWorld w, FillTable.Method vm) {
        int dot = vm.value().indexOf('.'), colon = vm.value().indexOf(':', dot);
        return w.liveStaticField(vm.value().substring(0, dot), vm.value().substring(dot + 1, colon), vm.value().substring(colon + 1));
    }

    private void recount() {
        Fills f = this;
        f.valueCounts.clear();
        f.ctorCount = f.getterCount = f.staticCount = f.enumCount = f.enumConstCount = f.objectMethodCount = 0;
        f.shapeCount = 0;
        for (Map<String, FillTable.Shape> m : f.mergeShapes.values()) f.shapeCount += m.size();
        for (ClassFill c : f.byClass.values()) {
            f.shapeCount += c.shapes.size();
            f.ctorCount += c.ctors.size();
            f.getterCount += c.getters.size();
            f.staticCount += c.statics.size();
            f.objectMethodCount += c.objectMethods.size();
            if (c.enumConsts != null) {
                f.enumCount++;
                f.enumConstCount += c.enumConsts.size();
            }
            for (FillTable.Method vm : c.values.values()) f.valueCounts.merge(vm.kind(), 1, Integer::sum);
        }
    }


    static boolean isEnumClass(FullShells g, String n) {
        int a = g.decl(n).access();
        return (a & Opcodes.ACC_ENUM) != 0 && (a & Opcodes.ACC_INTERFACE) == 0;
    }

    /** 열거형의 채울 상수 목록. 채울 수 없으면 null(추상 열거형·상수 몸통·리터럴 아닌 인자·채워지지 않는 생성자 사용). */
    static List<FillTable.EnumConst> enumConsts(FullShells g, FillTable ft, String n, Set<String> okCtor) {
        if ((g.decl(n).access() & Opcodes.ACC_ABSTRACT) != 0) return null;
        List<String> order = g.enumOrder(n);
        List<FillTable.EnumConst> consts = ft.enumConsts(n);
        if (order.isEmpty() || consts.size() != order.size()) return null;
        for (int i = 0; i < order.size(); i++) {
            FillTable.EnumConst ec = consts.get(i);
            if (ec.ordinal() != i || !ec.name().equals(order.get(i)) || ec.args() == null || !okCtor.contains(n + "#" + ec.ctorDesc())) return null;
        }
        return consts;
    }

    /** 단계가 가리키는 필드가 이 클래스에 있고(인스턴스, 서술자 같음), 인자 자리·리터럴이 서술자에 맞는지는 추출이 이미 봤다. */
    private static boolean stepsFit(FillTable.Ctor c, Decl d) {
        for (FillTable.Step s : c.steps()) {
            Integer acc = d.fieldAccess().get(s.field());
            if (acc == null || (acc & Opcodes.ACC_STATIC) != 0 || !s.desc().equals(d.fieldDescs().get(s.field()))) return false;
        }
        return true;
    }

    static List<String> kindCounts(Fills f) {
        List<String> r = new ArrayList<>();
        r.add("ctors=" + f.ctorCount);
        r.add("getters=" + f.getterCount);
        r.add("statics=" + f.staticCount);
        r.add("enums=" + f.enumCount + "(" + f.enumConstCount + " constants)");
        r.add("objectMethods=" + f.objectMethodCount);
        r.add("values=" + f.valueCounts);
        return r;
    }

    /** 그 클래스의 그 필드가 필드 리다이렉트({@code =>} 줄)인가. */
    private static boolean redirected(FullShells g, String owner, String name, String desc) {
        for (RedirectFieldChecks.Redirect r : g.existing.redirects()) if (r.decl().equals(owner) && r.name().equals(name) && r.desc().equals(desc)) return true;
        return false;
    }
}
