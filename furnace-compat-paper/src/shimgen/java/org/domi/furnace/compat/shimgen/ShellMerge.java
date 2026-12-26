// T-261: 이미 있는 클래스(손 shim·명세 생성 shim·패킷 생성물 — 호환 jar 의 클래스)에 Paper 1.21.1 서명표에는 있으나 빠진 멤버를 껍데기 멤버로 합친다.
// 합친 클래스는 원래 클래스 바이트 그대로에 멤버만 덧붙인 것이고, 껍데기 jar 에 같은 이름으로 들어간다 — 서버는 껍데기 jar 를 호환 jar 보다 앞에 둔다
// (표가 없는 빌드는 껍데기 jar 가 없으므로 지금과 같다). 손 shim 의 원래 메서드 바이트는 한 바이트도 바꾸지 않는다.
//
// 덧붙이는 것(FullShells 의 껍데기 멤버와 같은 모양·표지)
//  - 메서드·생성자: 던지는 몸통(NmsShell.unsupported) + @NmsShellMember. 추상은 떼고(손 하위가 구현하지 않았을 수 있다), 인터페이스면 default 가 된다.
//  - 정적 필드: 상수 값이 있으면 값 그대로(표지 없음), 없으면 선언만 + 표지(연결기 덫·리플렉션 다리가 막는다). NMS 범위에서만.
//  - 인스턴스 필드: 넣지 않는다(살아 있는 객체마다 메모리가 든다). 색인(INSTANCE_FIELDS 자원)에만 적어 리플렉션 다리가 "Paper 에 있으나 아직 없음"으로 센다.
// 넣지 않는 것(이유는 보고서에)
//  - 상위 형식(클래스 사슬·인터페이스)에서 이미 찾아지는 이름+서술자 — 덧붙이면 지금 잘 도는 상속 멤버를 던지는 몸통이 가린다.
//  - 손 하위 형식이 다른 인터페이스의 default 로 그 메서드를 받고 있는 것 — 덧붙이면 그 하위에서 클래스 메서드가 이기거나(던짐) default 가 둘이 된다.
//  - 합성 멤버(람다·다리 메서드 — 컴파일러 산물), 정적 초기화.
// 바닐라·Paper 의 몸통은 읽지도 옮기지도 않는다(서명표에 몸통이 없다).
//
// T-264 P3 핸들 다리: CraftBukkit 클래스(org/bukkit/craftbukkit/)의 빠진 인스턴스 메서드가 "상위 손 클래스 접근자 + NMS 반환형으로 좁힘" 꼴이면
// (상위 사슬에서 가장 가까운 클래스가 같은 이름·인자의 메서드를 반환형 R' 로 선언하고 Paper 반환형 R 이 Paper 계층에서 R' 의 하위) 던지는 몸통 대신
// 다리 몸통을 낸다: 상위 접근자를 불러 null 이거나 R 이면 R 로 돌려주고, 아니면 껍데기와 같은 UnsupportedNmsCall 로 던진다(형 변환 실패를
// ClassCastException 으로 새게 하지 않는다). 표지는 @CraftBridge(진짜 동작 — @NmsShellMember 아님). 설계: compat-craft-hierarchy-t264 3.4.
// 또 Paper 클래스의 컴파일러 다리(공변 반환의 넓은 서술자 — 서명표에는 합성 멤버가 없어 Paper 계층의 덮어쓰기 관계로 다시 계산한다)도 javac 처럼 낸다:
// 같은 클래스의 진짜 메서드나 위의 좁힘 다리를 불러 그대로 돌려준다(넓히기라 검사가 필요 없다). 이미 상위에서 찾아지면 넣지 않는다.
// 예: CraftWorld#getHandle()WorldGenLevel(Paper 상위 CraftRegionAccessor 의 서술자) → getHandle()ServerLevel.
package org.domi.furnace.compat.shimgen;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.domi.furnace.tools.extract.SigTable;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

final class ShellMerge {
    /** 껍데기 jar 안의 인스턴스 필드 색인(소유\t이름\t서술자\t접근 — 이름 들어감, 커밋 안 함). 리플렉션 다리 NmsShellFields 가 읽는다. */
    static final String INSTANCE_FIELDS = "META-INF/furnace/full-shells/instance-fields.tsv";
    /** 껍데기 jar 안의 합친 클래스 목록(한 줄에 하나) — 올리기 시험이 껍데기와 구별한다. */
    static final String MERGED = "META-INF/furnace/full-shells/merged-classes.txt";

    private final FullShells g;
    private final Set<String> overlay;
    /** 클래스 → 선언(머리·멤버). 호환 계층·라이브러리·JDK 에서 읽는다. */
    private final Map<String, Decl> decls = new HashMap<>();
    /** 상위 → 바로 아래 하위(호환 jar 의 클래스만 — 손 하위). */
    private final Map<String, List<String>> subtypes = new HashMap<>();
    private static final java.util.regex.Pattern ANONYMOUS = java.util.regex.Pattern.compile("\\$\\d");

    /** T-264 P3: 다리 몸통 표지(클래스 파일에만 남는다). */
    static final String CRAFT_BRIDGE = "Lorg/domi/furnace/compat/nms/CraftBridge;";
    private static final String CRAFT_PREFIX = "org/bukkit/craftbukkit/";
    /** 낸 다리(소유#이름서술자 — 역할 표의 b 칸). */
    final Set<String> bridges = new java.util.TreeSet<>();
    /** 낸 컴파일러 다리(넓히기 — 역할 표에는 합성이라 없다). */
    final Set<String> compilerBridges = new java.util.TreeSet<>();

    /** 덧붙인 멤버 수(종류별). */
    final Map<String, Integer> added = new TreeMap<>();
    /** 덧붙이지 않은 멤버 수(이유별). */
    final Map<String, Integer> notAdded = new TreeMap<>();
    /** 덧붙이지 않은 멤버(이유 → 목록, 보고서용). */
    final Map<String, List<String>> notAddedList = new TreeMap<>();
    /** 인스턴스 필드 색인 줄. */
    final List<String> instanceFields = new ArrayList<>();
    /** 합친 클래스 수 / 빠진 멤버가 없어 그대로인 클래스 수 / 호환 jar 밖이라 못 합친 클래스 수. */
    int mergedClasses;
    int completeClasses;
    final List<String> outsideOverlay = new ArrayList<>();

    private final Map<String, byte[]> shells;

    /** methods 에는 생성기가 컴파일용으로 붙인 던지는 몸통(@NmsUnlinked)이 없다 — 그것은 stubs 에 따로 둔다(2026-12-22). */
    record Decl(int access, String superName, List<String> interfaces, Map<String, Integer> methods, Map<String, Integer> fields, Set<String> stubs) {
        boolean isInterface() { return (access & Opcodes.ACC_INTERFACE) != 0; }
    }

    /** overlay: 합칠 수 있는 클래스(호환 jar 자신의 클래스 폴더에 있는 것). */
    ShellMerge(FullShells g, Set<String> overlay) { this(g, overlay, Map.of()); }

    /** shells: 이미 만든 껍데기(이름 → 바이트). 껍데기 참조 틀은 호환 쪽 바이트가 없으므로 손 하위의 상위 사슬을 껍데기로 읽는다. */
    ShellMerge(FullShells g, Set<String> overlay, Map<String, byte[]> shells) {
        this.g = g;
        this.menus = new ServerViewMenus(g.existing::bytesOf);
        this.overlay = overlay;
        this.shells = shells;
        for (String n : overlay) {
            Decl d = decl(n);
            if (d == null) continue;
            if (d.superName() != null) subtypes.computeIfAbsent(d.superName(), k -> new ArrayList<>()).add(n);
            for (String i : d.interfaces()) subtypes.computeIfAbsent(i, k -> new ArrayList<>()).add(n);
        }
    }

    /** 떼어 낸 생성기 몸통(소유 이름 서술자 — {@code shim-unimplemented.txt} 와 같은 꼴). NmsSymbols 가 "없음" 목록에서 뺀다. */
    static final String REPLACED_STUBS = "META-INF/furnace/full-shells/replaced-stubs.txt";
    private static final String UNLINKED = "Lorg/domi/furnace/compat/nms/NmsUnlinked;";
    final Set<String> replacedStubs = new java.util.TreeSet<>();

    /**
     * 생성기 몸통을 떼어도 되는가: Paper 가 이 클래스나 가장 가까운 상위에 추상 아닌 몸통을 선언한다(그 자리는 이 합치기나 껍데기가 채운다).
     * 상위 클래스에 없으면 Paper 인터페이스의 기본 메서드를 본다.
     */
    private boolean paperImplements(String n, String key) {
        List<String> chain = new ArrayList<>();
        for (String c = n; c != null; ) {
            SigTable.Cls k = g.paper.classes().get(c);
            if (k == null) break;
            Integer a = paperAccess(c, key);
            if (a != null && (a & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) return (a & Opcodes.ACC_ABSTRACT) == 0;
            chain.add(c);
            c = k.superName();
        }
        Set<String> seen = new HashSet<>();
        ArrayDeque<String> todo = new ArrayDeque<>();
        for (String c : chain) todo.addAll(g.paper.classes().get(c).interfaces());
        while (!todo.isEmpty()) {
            String i = todo.poll();
            SigTable.Cls k = g.paper.classes().get(i);
            if (k == null || !seen.add(i)) continue;
            Integer a = paperAccess(i, key);
            if (a != null && (a & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_ABSTRACT)) == 0) return true;
            todo.addAll(k.interfaces());
        }
        return false;
    }

    private Integer paperAccess(String owner, String key) {
        for (SigTable.Member m : g.paper.members(owner)) if (m.kind() == 'M' && (m.name() + m.desc()).equals(key)) return m.access();
        return null;
    }

    /** 떼어 낸 몸통 자리마다 실행 때 추상 아닌 몸통이 찾아지는지 결과 바이트로 다시 본다(아니면 AbstractMethodError 가 된다). */
    private void checkReplaced(Map<String, byte[]> merged) {
        Map<String, Decl> now = new HashMap<>();
        java.util.function.Function<String, Decl> at = n -> now.computeIfAbsent(n, k -> {
            byte[] b = merged.get(k);
            if (b == null) b = shells.get(k);
            if (b == null) b = g.existing.bytesOf(k);
            return b == null ? new Decl(0, null, List.of(), Map.of(), Map.of(), Set.of()) : read(b);
        });
        for (String line : replacedStubs) {
            String[] p = line.split(" ");
            String key = p[1] + p[2];
            Integer found = null;
            ArrayDeque<String> itfs = new ArrayDeque<>();
            for (String c = p[0]; c != null && found == null; c = at.apply(c).superName()) {
                found = at.apply(c).methods().get(key);
                itfs.addAll(at.apply(c).interfaces());
            }
            Set<String> seen = new HashSet<>();
            while ((found == null || (found & Opcodes.ACC_ABSTRACT) != 0) && !itfs.isEmpty()) {
                String i = itfs.poll();
                if (!seen.add(i)) continue;
                Integer a = at.apply(i).methods().get(key);
                if (a != null) found = a;
                itfs.addAll(at.apply(i).interfaces());
            }
            if (found == null || (found & Opcodes.ACC_ABSTRACT) != 0) throw new IllegalStateException("no body left for the removed generator stub: " + line);
        }
    }

    /** 이미 있는 범위 클래스마다 빠진 멤버를 합친다. 결과: 합친 클래스 이름 → 바이트(빠진 것이 없으면 넣지 않는다). */
    Map<String, byte[]> merge() {
        Map<String, byte[]> out = new TreeMap<>();
        for (Map.Entry<String, FullShells.Scope> e : g.scope.entrySet()) {
            String n = e.getKey();
            FullShells.Scope scope = e.getValue();
            if (scope == FullShells.Scope.API) continue;   // Furnace org.bukkit 재구현의 빈칸은 API 서명 관문(T-240) 몫
            if (g.shells.contains(n) || g.skipped.containsKey(n) || !g.existing.has(n)) continue;
            if (!overlay.contains(n)) {
                outsideOverlay.add(n);
                continue;
            }
            byte[] merged = mergeOne(n, scope);
            if (merged == null) completeClasses++;
            else {
                out.put(n, merged);
                mergedClasses++;
            }
        }
        checkReplaced(out);
        return out;
    }

    /** 플러그인이 만든 바닐라 창 클래스(Paper 인스턴스 필드를 더한다). */
    private final ServerViewMenus menus;

    /** 몹 목표(2026-12-22, OwnGoals): 쌍둥이 생성자를 더한 수 / 서버 보기의 canUse 다리를 껍데기 표지로 바꾼 수. */
    int goalTwins;

    private record Add(SigTable.Member m, int access, Object value, boolean shell, Bridge bridge, CraftConversions.Conv conv, boolean superCall) {
        Add(SigTable.Member m, int access, Object value, boolean shell) { this(m, access, value, shell, null, null, false); }
        Add(SigTable.Member m, int access, Object value, boolean shell, Bridge bridge) { this(m, access, value, shell, bridge, null, false); }
        Add(SigTable.Member m, int access, Object value, boolean shell, Bridge bridge, CraftConversions.Conv conv) { this(m, access, value, shell, bridge, conv, false); }
    }

    /** 다리 몸통이 부를 접근자(owner 의 name+desc). widen 이면 같은 클래스의 더 좁은 메서드를 그대로 돌려주고(컴파일러 다리), 아니면 Paper 반환형으로 좁힌다. */
    private record Bridge(String owner, String desc, boolean widen) {
        Bridge(String owner, String desc) { this(owner, desc, false); }
    }

    /** 손 shim 에 더해 채운 엔티티 데이터 칸 필드 수(D3). */
    int dataSlots;
    /** 손 shim 에 더해 채운 모양 정적 필드 수(T-263 S5). */
    int shapeTableFields;

    private byte[] mergeOne(String n, FullShells.Scope scope) {
        Decl own = decl(n);
        if (own == null) return null;
        boolean nms = scope == FullShells.Scope.NMS;
        List<Add> adds = new ArrayList<>();
        boolean craftClass = n.startsWith(CRAFT_PREFIX) && !own.isInterface();
        List<String> slotFields = new ArrayList<>();
        List<org.domi.furnace.tools.extract.FillTable.Shape> shapeFields = new ArrayList<>();
        boolean goal = menus.isGoal(n);
        boolean paperCanUse = false;
        SigTable.Member goalCanUse = null;
        for (SigTable.Member m : g.table(n).members(n)) {
            String key = m.name() + m.desc();
            String what = n + "#" + m.name() + (m.kind() == 'F' ? ":" : "") + m.desc();
            if ((m.access() & Opcodes.ACC_SYNTHETIC) != 0 || m.kind() == 'M' && (m.access() & Opcodes.ACC_BRIDGE) != 0) {
                skip("synthetic (compiler-made: lambdas, bridges)", what);
                continue;
            }
            if (m.name().equals("<clinit>")) continue;
            if (m.kind() == 'F') {
                if (own.fields().containsKey(key)) continue;
                if (fieldInherited(own, key)) {
                    skip("field already resolves through a supertype", what);
                    continue;
                }
                if ((m.access() & Opcodes.ACC_STATIC) == 0 && menus.is(n)) {
                    // 플러그인이 만든 바닐라 창(2026-12-21, ServerViewMenus): Paper 생성자가 채우는 필드 — 서버 창 보기에서는 비어 있고 몸통 복사가 가드를 끼운다
                    adds.add(new Add(m, m.access() & 0xFFFF, null, false));
                    count("instance field (plugin-built menu)");
                    continue;
                }
                if ((m.access() & Opcodes.ACC_STATIC) == 0) {
                    instanceFields.add(n + "\t" + m.name() + "\t" + m.desc() + "\t" + (m.access() & 0xFFFF));
                    count("instance field (index only)");
                    continue;
                }
                if (!nms) {
                    // 연결기 덫은 NMS 이름만 본다 — 밖 범위의 값 없는 정적 필드는 조용히 null 을 줄 것이라 넣지 않는다
                    skip("static field outside the NMS scope (the linker trap does not see it)", what);
                    continue;
                }
                if (g.dataSlotField(n, m)) {
                    // 엔티티 데이터 D3: 칸 필드 — 손 shim 의 정적 초기화 앞에서 NmsEntityData.accessor 로 채운다
                    adds.add(new Add(m, m.access() & 0xFFFF, null, false));
                    slotFields.add(m.name());
                    count("entity data slot field (D3)");
                    continue;
                }
                org.domi.furnace.tools.extract.FillTable.Shape sx = g.fills == null ? null : g.fills.shape(n, m.name());
                if (sx != null && sx.desc().equals(m.desc())) {
                    // T-263 S5: 모양 정적 필드 — 손 shim 의 정적 초기화 앞에서 NmsShapeTables 로 채운다(바닐라 값, 객체 별칭 그대로)
                    adds.add(new Add(m, m.access() & 0xFFFF, null, false));
                    shapeFields.add(sx);
                    count("shape table field (T-263 S5)");
                    continue;
                }
                Object value = (m.access() & Opcodes.ACC_FINAL) != 0 ? g.constant(n, m.name()) : null;
                adds.add(new Add(m, m.access() & 0xFFFF, value, value == null));
                count(value == null ? "static field" : "constant field (value)");
                continue;
            }
            if (goal && key.equals(OwnGoals.CAN_USE) && (m.access() & Opcodes.ACC_ABSTRACT) == 0) {
                paperCanUse = true;
                if (!own.methods().containsKey(key)) goalCanUse = m;   // 추상 목표 클래스(MoveToBlockGoal 등)는 @each 다리를 받지 않는다 — 여기서 더한다
                continue;
            }
            if (goal && m.name().equals("<init>") && own.methods().containsKey(key)) {
                // 손 생성자(서버 목표를 만든다)의 쌍둥이: 하위 클래스가 부르는 Paper 생성자 — 몸통 복사가 채운다
                SigTable.Member t = new SigTable.Member('M', Opcodes.ACC_PUBLIC | Opcodes.ACC_SYNTHETIC, n, m.name(), OwnGoals.twin(m.desc()), null);
                adds.add(new Add(t, t.access(), null, true));
                goalTwins++;
                count("twin constructor (plugin-built goal)");
                continue;
            }
            if (own.methods().containsKey(key)) continue;
            if (g.serverVirtual(n, key)) {
                adds.add(new Add(m, m.access() & 0xFFFF & ~Opcodes.ACC_ABSTRACT, null, false));
                count("server virtual (entity save/read)");
                continue;
            }
            boolean isCtor = m.name().equals("<init>");
            boolean isStatic = (m.access() & Opcodes.ACC_STATIC) != 0;
            boolean isPrivate = (m.access() & Opcodes.ACC_PRIVATE) != 0;
            if (isCtor && own.isInterface()) continue;
            if (!isCtor && !isStatic && !isPrivate && menus.handSuper(n, key) != null) {
                // 플러그인이 만든 바닐라 창(2026-12-21): Paper 가 다시 선언한 메서드(ChestMenu.stillValid 등) — 손 상위가 서버 창 보기를 맡으므로 "상위로 넘기기"
                // 몸통을 껍데기 표지와 함께 더한다(몸통 복사가 Paper 몸통 + 보기 가드로 바꾼다. 못 바꾸면 지금처럼 상위가 돈다)
                adds.add(new Add(m, m.access() & 0xFFFF & ~(Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE), null, true, null, null, true));
                count("super call (plugin-built menu override)");
                continue;
            }
            if (!isCtor && (methodInherited(own, key, (m.access() & Opcodes.ACC_ABSTRACT) == 0) || methodInherited(own, key) && handSubtypesImplement(n, key) && !(n.startsWith("net/minecraft/") && copiedSubtypeNeeds(n, key)))
                    && !ServerVirtuals.staysShell(n, key) && !packetBody(n, key, m.access())) {
                skip("method already resolves through a supertype", what);
                continue;
            }
            boolean subDeclares = false;
            if (!isCtor && !isStatic && !isPrivate) {
                Boolean clash = subtypeClash(n, own, key);
                if (clash == null) {
                    skip("a hand subtype inherits it as a default from another interface", what);
                    continue;
                }
                subDeclares = clash;
            }
            int acc = m.access() & 0xFFFF & ~(Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE);
            if (subDeclares && (acc & Opcodes.ACC_FINAL) != 0) {
                acc &= ~Opcodes.ACC_FINAL;   // 손 하위가 같은 메서드를 덮는다 — final 이면 그 하위가 올라가지 않는다
                g.deviationPublic("merged method made non-final: a hand subtype overrides it", what);
            }
            if ((m.access() & Opcodes.ACC_ABSTRACT) != 0) g.deviationPublic("merged abstract method given a throwing body (hand subtypes may not implement it)", what);
            Bridge bridge = isCtor || isStatic || isPrivate || own.isInterface() || !n.startsWith(CRAFT_PREFIX) ? null : narrowingTarget(n, own, m);
            if (bridge != null) {
                adds.add(new Add(m, acc, null, false, bridge));
                bridges.add(n + "#" + m.name() + m.desc());
                count("bridge (narrowing accessor, T-264 P3)");
                continue;
            }
            CraftConversions.Conv conv = isStatic && !own.isInterface() ? g.conversions.match(n, m) : null;
            if (conv != null) {
                adds.add(new Add(m, acc, null, false, null, conv));
                count("conversion (registry value, T-264 P4)");
                continue;
            }
            adds.add(new Add(m, acc, null, true));
            count(isCtor ? "constructor" : isStatic ? "static method" : "method");
        }
        if (craftClass) addCompilerBridges(n, own, adds);
        Set<String> dropped = new HashSet<>();
        for (String key : own.stubs()) {
            if (!paperImplements(n, key)) continue;
            dropped.add(key);
            replacedStubs.add(n + " " + key.substring(0, key.indexOf('(')) + " " + key.substring(key.indexOf('(')));
        }
        List<String> itfs = nms ? missingInterfaces(n, own, adds) : List.of();
        if (adds.isEmpty() && dropped.isEmpty() && itfs.isEmpty() && !goal) return null;
        boolean shellCanUse = paperCanUse;
        SigTable.Member addCanUse = goalCanUse;
        byte[] original = g.existing.bytesOf(n);
        ClassReader cr = new ClassReader(original);
        ClassWriter cw = new ClassWriter(cr, 0);   // 원래 메서드는 바이트 그대로 복사된다
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            private boolean sawClinit;

            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                if (itfs.isEmpty()) {
                    super.visit(version, access, name, signature, superName, interfaces);
                    return;
                }
                List<String> all = new ArrayList<>(interfaces == null ? List.of() : List.of(interfaces));
                all.addAll(itfs);
                StringBuilder sig = signature == null ? null : new StringBuilder(signature);
                if (sig != null) for (String i : itfs) sig.append('L').append(i).append(';');
                super.visit(version, access, name, sig == null ? null : sig.toString(), superName, all.toArray(String[]::new));
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                boolean canUse = goal && (name + descriptor).equals(OwnGoals.CAN_USE);
                // Paper 가 이 클래스에서 다시 선언하지 않은 canUse 의 @each 다리는 뺀다 — 플러그인이 만든 목표는 Paper 처럼 상위의 몸통으로 가야 한다(서버 보기는 상위 가드가 맡는다)
                if (canUse && !shellCanUse) return null;
                if (dropped.contains(name + descriptor)) return null;   // 생성기가 컴파일용으로 붙인 던지는 몸통 — Paper 자리의 몸통이 대신한다
                MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
                if (canUse) {
                    mv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();   // 몸통 복사가 "보기면 서버, 아니면 Paper 몸통"으로 바꾼다
                    return new MethodVisitor(Opcodes.ASM9, mv) { };   // 감싸야 한다 — ClassWriter 의 방문자를 그대로 주면 ASM 이 원래 바이트를 통째로 베껴 표지가 사라진다
                }
                if (!name.equals("<clinit>") || slotFields.isEmpty() && shapeFields.isEmpty()) return mv;
                sawClinit = true;
                // 손 shim 의 정적 초기화 맨 앞에 칸 필드 채우기를 끼운다(곧은 코드·지역 변수 없음 — 뒤의 프레임은 그대로 맞는다)
                return new MethodVisitor(Opcodes.ASM9, mv) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        for (String f : slotFields) FullShells.putDataSlot(this, n, f);
                        for (var x : shapeFields) ShapeValue.parse(x.value()).emitPut(this, n, x.field(), x.desc());
                    }

                    @Override
                    public void visitMaxs(int maxStack, int maxLocals) {
                        super.visitMaxs(Math.max(maxStack, shapeFields.isEmpty() ? 2 : ShapeValue.MAX_STACK), maxLocals);
                    }
                };
            }

            @Override
            public void visitEnd() {
                if ((!slotFields.isEmpty() || !shapeFields.isEmpty()) && !sawClinit) {
                    MethodVisitor ci = cv.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
                    ci.visitCode();
                    for (String f : slotFields) FullShells.putDataSlot(ci, n, f);
                    for (var x : shapeFields) ShapeValue.parse(x.value()).emitPut(ci, n, x.field(), x.desc());
                    ci.visitInsn(Opcodes.RETURN);
                    ci.visitMaxs(shapeFields.isEmpty() ? 2 : ShapeValue.MAX_STACK, 0);
                    ci.visitEnd();
                }
                if (addCanUse != null) {
                    MethodVisitor mv = cv.visitMethod(addCanUse.access() & 0xFFFF, addCanUse.name(), addCanUse.desc(), null, null);
                    mv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();
                    mv.visitCode();
                    OwnGoals.serverCanUse(mv);
                    mv.visitMaxs(1, 1);
                    mv.visitEnd();
                    count("canUse of an abstract goal (plugin-built goal)");
                }
                dataSlots += slotFields.size();
                shapeTableFields += shapeFields.size();
                for (Add a : adds) {
                    if (a.m().kind() == 'F') {
                        FieldVisitor fv = cv.visitField(a.access(), a.m().name(), a.m().desc(), a.m().signature(), a.value());
                        if (a.shell()) fv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();
                        fv.visitEnd();
                    } else if (a.superCall()) {
                        MethodVisitor mv = cv.visitMethod(a.access(), a.m().name(), a.m().desc(), a.m().signature(), null);
                        mv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();
                        mv.visitCode();
                        ServerViewMenus.superCall(mv, own.superName(), a.m().name(), a.m().desc());
                        mv.visitMaxs(ServerViewMenus.superCallStack(a.m().desc()), Type.getArgumentsAndReturnSizes(a.m().desc()) >> 2);
                        mv.visitEnd();
                    } else if (g.serverVirtual(n, a.m().name() + a.m().desc())) {
                        ServerVirtuals.body(cv.visitMethod(a.access(), a.m().name(), a.m().desc(), a.m().signature(), null), n, a.m().name() + a.m().desc());
                    } else if (a.bridge() != null) {
                        bridgeBody(cv, n, a.access(), a.m(), a.bridge());
                    } else if (a.conv() != null) {
                        CraftConversions.body(cv.visitMethod(a.access(), a.m().name(), a.m().desc(), a.m().signature(), null), n, a.m(), a.conv());
                    } else {
                        if (!valueBody(cv, n, a.access(), a.m()) && !linkBody(cv, n, a.access(), a.m())) body(cv, n, a.access(), a.m());
                    }
                }
                super.visitEnd();
            }
        }, 0);
        return cw.toByteArray();
    }

    /**
     * Paper 클래스가 직접 구현하는데 손 shim 에는 빠진 NMS 인터페이스(2026-12-22: 툴팁이 {@code ItemEnchantments} 를 {@code TooltipProvider} 로 형 변환하다
     * 던졌다). 껍데기 세계에 있는 인터페이스이고 그 추상 메서드가 모두 손 shim·더한 멤버·상위에 있을 때만 — 하나라도 없으면 그대로 두고 보고서에 적는다.
     * 제네릭 인터페이스는 형 인자를 지어내지 않도록 넣지 않는다.
     */
    private List<String> missingInterfaces(String n, Decl own, List<Add> adds) {
        SigTable.Cls paper = g.table(n).classes().get(n);
        if (paper == null || paper.interfaces().isEmpty()) return List.of();
        Set<String> have = interfaceClosure(own, null);
        if (have == null) return List.of();
        Set<String> declared = new java.util.HashSet<>(own.methods().keySet());
        for (Add a : adds) if (a.m().kind() == 'M') declared.add(a.m().name() + a.m().desc());
        List<String> out = new ArrayList<>();
        for (String i : paper.interfaces()) {
            if (have.contains(i) || !i.startsWith("net/minecraft/")) continue;
            String why = interfaceGap(i, own, declared);
            if (why != null) {
                skip("interface not added: " + why, n + " implements " + i);
                continue;
            }
            out.add(i);
            count("interface");
        }
        return out;
    }

    /** 인터페이스를 못 더하는 까닭(더할 수 있으면 null). */
    private String interfaceGap(String itf, Decl own, Set<String> declared) {
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(itf));
        Set<String> seen = new java.util.HashSet<>();
        while (!todo.isEmpty()) {
            String i = todo.poll();
            if (!seen.add(i) || !i.startsWith("net/minecraft/")) continue;
            SigTable.Cls ci = g.table(i).classes().get(i);
            if (ci == null || !g.shells.contains(i) && !g.existing.has(i)) return "it is not in the shell world";
            if (ci.signature() != null && ci.signature().startsWith("<")) return "it is generic";
            for (SigTable.Member m : g.table(i).members(i)) {
                String key = m.name() + m.desc();
                if (m.kind() != 'M' || (m.access() & Opcodes.ACC_ABSTRACT) == 0) continue;
                if (!declared.contains(key) && !methodInherited(own, key)) return "an abstract method has no body in the hand shim";
            }
            todo.addAll(ci.interfaces());
        }
        return null;
    }

    /** T-263 G0: 바닐라·Paper 가 같은 짧은 값 몸통(빈 void·리터럴·인자·살아 있는 정적 필드 반환)이면 그 몸통(표지 없음). */
    private boolean valueBody(ClassVisitor cv, String owner, int acc, SigTable.Member m) {
        if (g.fills == null || (acc & Opcodes.ACC_ABSTRACT) != 0) return false;
        org.domi.furnace.tools.extract.FillTable.Method vm = g.fills.mergeValue(owner, m.name() + m.desc());
        if (vm == null) return false;
        FullShells.valueBody(cv.visitMethod(acc, m.name(), m.desc(), m.signature(), null), m, vm);
        g.valueFilled.add(owner + "#" + m.name() + m.desc());
        count("value body (T-263 G0)");
        return true;
    }

    /** T-263: 연결 줄이 있으면 연결 몸통(표지 없음 — 연결기가 "있음"으로 본다). */
    private boolean linkBody(ClassVisitor cv, String owner, int acc, SigTable.Member m) {
        if (!g.links.has(owner, m.name() + m.desc())) return false;
        MethodVisitor mv = cv.visitMethod(acc, m.name(), m.desc(), m.signature(), null);
        if (g.links.emit(mv, owner, acc, m.name(), m.desc())) {
            count("linked (T-263)");
            return true;
        }
        // 대상이 안 맞음 — 문제는 links.problems 에 있고 생성 끝에 멈춘다. 여기서는 던지는 몸통으로 메서드를 마저 쓴다.
        mv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();
        throwing(mv, owner, acc, m);
        return true;
    }

    /** 던지는 몸통(FullShells.shellBody 와 같은 모양). 프레임이 필요 없는 곧은 코드라 크기를 직접 적는다. */
    private static void body(ClassVisitor cv, String owner, int acc, SigTable.Member m) {
        MethodVisitor mv = cv.visitMethod(acc, m.name(), m.desc(), m.signature(), null);
        mv.visitAnnotation(FullShells.SHELL_MEMBER, false).visitEnd();
        throwing(mv, owner, acc, m);
    }

    private static void throwing(MethodVisitor mv, String owner, int acc, SigTable.Member m) {
        mv.visitCode();
        mv.visitLdcInsn(owner.replace('/', '.') + "#" + m.name() + m.desc());
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, FullShells.SHELL_HELPER, "unsupported", "(Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
        mv.visitInsn(Opcodes.ATHROW);
        int locals = (Type.getArgumentsAndReturnSizes(m.desc()) >> 2) - ((acc & Opcodes.ACC_STATIC) != 0 ? 1 : 0);
        mv.visitMaxs(1, locals);
        mv.visitEnd();
    }

    /**
     * 다리 몸통: {@code this.<name>(args)} 를 상위 접근자(R')로 부르고, null 이거나 R 이면 R 로 돌려준다. 아니면 껍데기와 같은 문구로 던진다.
     * 지역 변수에 아무것도 넣지 않으므로 두 프레임 모두 "들어올 때와 같은 지역 + 스택에 R' 하나"(F_SAME1)다.
     */
    private static void bridgeBody(ClassVisitor cv, String owner, int acc, SigTable.Member m, Bridge b) {
        MethodVisitor mv = cv.visitMethod(acc, m.name(), m.desc(), m.signature(), null);
        mv.visitAnnotation(CRAFT_BRIDGE, false).visitEnd();
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        int slot = 1;
        for (Type t : Type.getArgumentTypes(m.desc())) {
            mv.visitVarInsn(t.getOpcode(Opcodes.ILOAD), slot);
            slot += t.getSize();
        }
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, b.owner(), m.name(), b.desc(), false);
        if (b.widen()) {
            mv.visitInsn(Opcodes.ARETURN);
            mv.visitMaxs(Math.max(slot, 1), slot);
            mv.visitEnd();
            return;
        }
        String wide = Type.getReturnType(b.desc()).getInternalName();
        String narrow = Type.getReturnType(m.desc()).getInternalName();
        org.objectweb.asm.Label ok = new org.objectweb.asm.Label();
        org.objectweb.asm.Label fail = new org.objectweb.asm.Label();
        mv.visitInsn(Opcodes.DUP);
        mv.visitJumpInsn(Opcodes.IFNULL, ok);
        mv.visitInsn(Opcodes.DUP);
        mv.visitTypeInsn(Opcodes.INSTANCEOF, narrow);
        mv.visitJumpInsn(Opcodes.IFEQ, fail);
        mv.visitLabel(ok);
        mv.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{wide});
        mv.visitTypeInsn(Opcodes.CHECKCAST, narrow);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitLabel(fail);
        mv.visitFrame(Opcodes.F_SAME1, 0, null, 1, new Object[]{wide});
        mv.visitInsn(Opcodes.POP);
        mv.visitLdcInsn(owner.replace('/', '.') + "#" + m.name() + m.desc());
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, FullShells.SHELL_HELPER, "unsupported", "(Ljava/lang/String;)Ljava/lang/RuntimeException;", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(Math.max(slot, 2), slot);
        mv.visitEnd();
    }

    /**
     * 좁힘 다리의 대상: 상위 클래스 사슬(호환 jar 의 원래 바이트)에서 가장 가까운, 같은 이름·인자의 인스턴스 메서드(합성 다리 아님, 이 클래스에서 부를 수
     * 있는 접근)로 반환형 R' 가 참조형이고 Paper 반환형 R 이 Paper 계층에서 R' 의 하위인 것. R 이 실행 때 없으면(만들지 못한 껍데기) 다리를 내지 않는다.
     */
    private Bridge narrowingTarget(String n, Decl own, SigTable.Member m) {
        Type ret = Type.getReturnType(m.desc());
        if (ret.getSort() != Type.OBJECT) return null;
        String narrow = ret.getInternalName();
        // 바닐라 형(net/minecraft)으로 좁히는 것만(핸들 접근자 — shim 객체는 바닐라 클래스라 맞는지 시험이 본다). API·CraftBukkit 형으로 좁히는 것(예: 블록
        // 상태의 getInventory()ChiseledBookshelfInventory)은 Furnace 가 그 형의 객체를 아직 주지 않아 다리가 늘 던질 것이다 — 살아 있다고 세지 않게 껍데기로 둔다(d 칸)
        if (!narrow.startsWith("net/minecraft/") || !available(narrow)) return null;
        String prefix = m.name() + m.desc().substring(0, m.desc().indexOf(')') + 1);
        for (String s = own.superName(); s != null; ) {
            Decl d = decl(s);
            if (d == null) return null;
            for (Map.Entry<String, Integer> e : d.methods().entrySet()) {
                String key = e.getKey();
                int a = e.getValue();
                if (!key.startsWith(prefix) || key.length() == prefix.length()) continue;
                if ((a & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_BRIDGE | Opcodes.ACC_SYNTHETIC)) != 0) continue;
                if ((a & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED)) == 0 && !samePackage(s, n)) continue;
                Type wide = Type.getType(key.substring(prefix.length()));
                if (wide.getSort() != Type.OBJECT || wide.getInternalName().equals(narrow)) continue;
                if (paperSubtype(narrow, wide.getInternalName())) return new Bridge(s, key.substring(m.name().length()));
            }
            s = d.superName();
        }
        return null;
    }

    /**
     * javac 가 Paper 클래스에 만든 공변 반환 다리를 다시 만든다. 이 클래스의 Paper 인스턴스 메서드 N(args)R 마다, Paper 상위 형식(클래스·인터페이스)이
     * 같은 이름·인자를 다른 반환형 R'(R 이 R' 의 하위)로 선언하면 N(args)R' 다리가 필요하다. 대상 N(args)R 이 이 클래스의 진짜 메서드(원래 바이트)거나
     * 이번에 낸 좁힘 다리일 때만 낸다 — 던지는 껍데기를 부르는 다리는 살아 있는 것처럼 보이면 안 된다. 이미 있거나 상위에서 찾아지는 서술자는 넣지 않는다.
     */
    private void addCompilerBridges(String n, Decl own, List<Add> adds) {
        Set<String> live = new HashSet<>();
        for (Map.Entry<String, Integer> e : own.methods().entrySet()) {
            if ((e.getValue() & (Opcodes.ACC_STATIC | Opcodes.ACC_BRIDGE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_PRIVATE)) == 0) live.add(e.getKey());
        }
        Set<String> taken = new HashSet<>(own.methods().keySet());
        for (Add a : adds) {
            if (a.m().kind() != 'M') continue;
            taken.add(a.m().name() + a.m().desc());
            if (a.bridge() != null) live.add(a.m().name() + a.m().desc());
        }
        List<Add> more = new ArrayList<>();
        for (SigTable.Member m : g.table(n).members(n)) {
            String key = m.name() + m.desc();
            if (m.kind() != 'M' || !live.contains(key) || m.name().equals("<init>")) continue;
            if ((m.access() & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC | Opcodes.ACC_BRIDGE)) != 0) continue;
            Type ret = Type.getReturnType(m.desc());
            if (ret.getSort() != Type.OBJECT) continue;
            String args = m.desc().substring(0, m.desc().indexOf(')') + 1);
            for (String wideDesc : overriddenDescs(n, m.name(), args)) {
                if (wideDesc.equals(m.desc())) continue;
                String wk = m.name() + wideDesc;
                String what = n + "#" + wk;
                if (taken.contains(wk)) continue;
                Type wr = Type.getReturnType(wideDesc);
                if (wr.getSort() != Type.OBJECT || !paperSubtype(ret.getInternalName(), wr.getInternalName())) continue;
                // 실행 때 계층에서도 하위여야 한다 — Furnace 손 클래스가 Paper 의 인터페이스를 아직 안 가지면(계층 기준선의 interfaces 줄) 다리가 그 형이 아닌 값을 돌려준다
                if (!furnaceSubtype(ret.getInternalName(), wr.getInternalName())) continue;
                if (methodInherited(own, wk) || subtypeClash(n, own, wk) == null) continue;
                int acc = (m.access() & 0xFFFF & ~(Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_FINAL)) | Opcodes.ACC_BRIDGE | Opcodes.ACC_SYNTHETIC;
                more.add(new Add(new SigTable.Member('M', acc, n, m.name(), wideDesc, null), acc, null, false, new Bridge(n, m.desc(), true)));
                taken.add(wk);
                compilerBridges.add(what);
                count("compiler bridge (widening, T-264 P3)");
            }
        }
        adds.addAll(more);
    }

    /** Paper 상위 형식(자기 제외)이 선언한 같은 이름·인자의 인스턴스 메서드 서술자들. */
    private Set<String> overriddenDescs(String n, String name, String args) {
        Set<String> out = new java.util.TreeSet<>();
        ArrayDeque<String> todo = new ArrayDeque<>();
        SigTable.Cls self = g.paper.classes().get(n);
        if (self == null) return out;
        if (self.superName() != null) todo.add(self.superName());
        todo.addAll(self.interfaces());
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String t = todo.poll();
            if (!seen.add(t)) continue;
            SigTable table = g.paper.classes().containsKey(t) ? g.paper : g.api.classes().containsKey(t) ? g.api : null;
            if (table == null) continue;
            for (SigTable.Member mm : table.members(t)) {
                if (mm.kind() == 'M' && mm.name().equals(name) && mm.desc().startsWith(args) && (mm.access() & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) out.add(mm.desc());
            }
            SigTable.Cls c = table.classes().get(t);
            if (c.superName() != null) todo.add(c.superName());
            todo.addAll(c.interfaces());
        }
        return out;
    }

    private boolean available(String type) {
        return type.startsWith("java/") || g.shells.contains(type) || g.existing.info(type) != null;
    }

    private static boolean samePackage(String a, String b) {
        return a.substring(0, Math.max(0, a.lastIndexOf('/'))).equals(b.substring(0, Math.max(0, b.lastIndexOf('/'))));
    }

    /**
     * 실행 때 계층에서 sub 가 sup 의 하위인가: 호환 jar·라이브러리에 있는 형식은 그 바이트의 머리, 껍데기로 만든 형식은 Paper 표(껍데기는 Paper 머리대로
     * 만든다)로 본다. 모르는 형식을 지나면 아니라고 본다.
     */
    private boolean furnaceSubtype(String sub, String sup) {
        if (sup.equals("java/lang/Object")) return true;
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(sub));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String t = todo.poll();
            if (!seen.add(t)) continue;
            if (t.equals(sup)) return true;
            Decl d = g.shells.contains(t) ? null : decl(t);
            if (d != null) {
                if (d.superName() != null) todo.add(d.superName());
                todo.addAll(d.interfaces());
                continue;
            }
            if (!g.shells.contains(t)) continue;
            SigTable.Cls c = g.table(t).classes().get(t);
            if (c == null) continue;
            if (c.superName() != null) todo.add(c.superName());
            todo.addAll(c.interfaces());
        }
        return false;
    }

    /** Paper 서버 표(없으면 API 표)의 계층에서 sub 가 sup 의 하위(같음 포함)인가. Object 는 모두의 상위. */
    private boolean paperSubtype(String sub, String sup) {
        if (sup.equals("java/lang/Object")) return true;
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(sub));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String t = todo.poll();
            if (!seen.add(t)) continue;
            if (t.equals(sup)) return true;
            SigTable.Cls c = g.paper.classes().get(t);
            if (c == null) c = g.api.classes().get(t);
            if (c == null) continue;
            if (c.superName() != null) todo.add(c.superName());
            todo.addAll(c.interfaces());
        }
        return false;
    }

    // ───────────────────────── 해석 검사 ─────────────────────────

    /** 상위 사슬(클래스)·상위 인터페이스에서 이름+서술자 필드가 찾아지나(private 은 다른 클래스에서 못 쓰므로 뺀다). 모르는 상위가 있으면 찾아지는 것으로 본다. */
    private boolean fieldInherited(Decl own, String key) {
        ArrayDeque<String> todo = new ArrayDeque<>(own.interfaces());
        if (own.superName() != null) todo.add(own.superName());
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            Decl d = decl(s);
            if (d == null) return true;   // 모르면 덧붙이지 않는다(가릴 수 있다)
            Integer a = d.fields().get(key);
            if (a != null && (a & Opcodes.ACC_PRIVATE) == 0) return true;
            todo.addAll(d.interfaces());
            if (d.superName() != null) todo.add(d.superName());
        }
        return false;
    }

    /** 상위 클래스 사슬의 private 아닌 메서드, 상위 인터페이스의 private·static 아닌 메서드에서 찾아지나. 모르는 상위가 있으면 찾아지는 것으로 본다. */
    /**
     * 패킷 클래스가 스스로 갖는 메서드(본문 쓰기, 건너뛰어도 되는지) — 손 Packet 인터페이스의 default 로 풀리더라도 Paper 의 몸통을 더한다.
     * default 는 서버 코덱 다리로 가고, 다리가 없는 종류는 다시 이 클래스의 쓰기로 돌아와 끝없이 돈다.
     */
    private static boolean packetBody(String owner, String key, int access) {
        return owner.startsWith("net/minecraft/network/protocol/") && (access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE)) == 0
                && (key.equals("write(Lnet/minecraft/network/FriendlyByteBuf;)V") || key.equals("isSkippable()Z"));
    }

    private boolean methodInherited(Decl own, String key) { return methodInherited(own, key, false); }

    /** needBody: 추상 선언만 찾아지면 "없음"으로 본다(Paper 는 이 클래스에 몸통이 있는데 넣지 않으면 부를 때 AbstractMethodError 다, 2026-12-22). */
    private boolean methodInherited(Decl own, String key, boolean needBody) {
        int skip = Opcodes.ACC_PRIVATE | (needBody ? Opcodes.ACC_ABSTRACT : 0);
        for (String s = own.superName(); s != null; ) {
            Decl d = decl(s);
            if (d == null) return true;
            Integer a = d.methods().get(key);
            if (a != null && (a & skip) == 0) return true;
            s = d.superName();
        }
        Set<String> itfs = interfaceClosure(own, null);
        if (itfs == null) return true;
        for (String i : itfs) {
            Integer a = decl(i).methods().get(key);
            if (a != null && (a & (skip | Opcodes.ACC_STATIC)) == 0) return true;
        }
        return false;
    }

    /**
     * 위에는 추상 선언만 있어도 실제 객체가 되는 손 하위(자신 포함)가 모두 몸통을 갖나. 그러면 덧붙일 것이 없다 — 덧붙이면 그 던지는 몸통 때문에
     * 플러그인 로더가 이 클래스 이름으로 부른 호출을 막아, 하위의 몸통이 있어도 못 부른다(FAWE 의 CraftBlockData#getAsString, 2026-12-22).
     */
    private boolean handSubtypesImplement(String n, String key) {
        ArrayDeque<String> todo = new ArrayDeque<>(List.of(n));
        Set<String> seen = new HashSet<>();
        boolean any = false;
        while (!todo.isEmpty()) {
            String t = todo.poll();
            Decl d = decl(t);
            if (d == null || !seen.add(t)) continue;
            todo.addAll(subtypes.getOrDefault(t, List.of()));
            if (d.isInterface() || (d.access() & Opcodes.ACC_ABSTRACT) != 0) continue;
            Integer a = d.methods().get(key);
            boolean body = a != null ? (a & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0 : methodInherited(d, key, true);
            if (!body) return false;
            any = true;
        }
        return any;
    }

    /**
     * 손 shim 에 없는 Paper 익명 하위(AbstractHorse$1 extends SimpleContainer) 가운데 제 사슬에 몸통이 없어 n 의 것에 기대는 것이 있나. 몸통 복사가 그런
     * 클래스를 나중에 만들므로, 손 하위만 보고 덧붙이기를 거르면 그 객체에서 AbstractMethodError 가 난다(2026-12-22). NMS 에만 본다 — Craft 의 익명 클래스는
     * 손으로 쓴 Craft 코드의 것이라 Furnace 에서 만들어지지 않는다(CraftItemStack$3 등).
     */
    private boolean copiedSubtypeNeeds(String n, String key) {
        for (Map.Entry<String, SigTable.Cls> e : g.paper.classes().entrySet()) {
            String name = e.getKey();
            if (!ANONYMOUS.matcher(name).find() || g.existing.bytesOf(name) != null || !paperSubtype(name, n)) continue;
            boolean own = false;
            for (String c = name; c != null && !c.equals(n) && !own; ) {
                SigTable.Cls k = g.paper.classes().get(c);
                if (k == null) break;
                Integer a = paperAccess(c, key);
                own = a != null && (a & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0;
                c = k.superName();
            }
            if (!own) return true;
        }
        return false;
    }

    /**
     * 손 하위 형식에서 덧붙일 인스턴스 메서드가 문제를 일으키나. null = 어떤 하위가 (이 형식을 거치지 않는) 인터페이스에서 그 메서드를 받고 그 사이 클래스가 선언하지
     * 않는다(덧붙이면 그 하위의 해석이 바뀐다 — 넣지 않는다). true = 문제 없고 어떤 하위가 그 메서드를 직접 선언한다(덮는다). false = 문제 없음.
     */
    private Boolean subtypeClash(String n, Decl own, String key) {
        Set<String> above = interfaceClosure(own, null);
        Set<String> exclude = new HashSet<>(above == null ? Set.of() : above);
        exclude.add(n);
        boolean[] declares = {false};
        Set<String> seen = new HashSet<>();
        if (!walkSubtypes(n, key, exclude, false, declares, seen)) return null;
        return declares[0];
    }

    /** covered: 위쪽 사이 클래스가 이미 선언해 아래는 그 클래스 메서드를 받는다. 문제 있으면 false. */
    private boolean walkSubtypes(String t, String key, Set<String> exclude, boolean covered, boolean[] declares, Set<String> seen) {
        for (String sub : subtypes.getOrDefault(t, List.of())) {
            if (!seen.add(sub + (covered ? "+" : "-"))) continue;
            Decl d = decl(sub);
            if (d == null) continue;
            boolean c = covered;
            Integer a = d.methods().get(key);
            if (a != null && (a & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) {
                declares[0] = true;
                if (!d.isInterface()) c = true;
            }
            if (!c) {
                Set<String> itfs = interfaceClosure(d, exclude);
                if (itfs == null) return false;
                for (String i : itfs) {
                    Integer ia = decl(i).methods().get(key);
                    // 추상 선언만 물려받는 하위는 지금 몸통이 없는 것이다 — 덧붙인 클래스 메서드가 그 자리를 채운다(2026-12-22)
                    if (ia != null && (ia & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE | Opcodes.ACC_ABSTRACT)) == 0) return false;
                }
            }
            if (!walkSubtypes(sub, key, exclude, c, declares, seen)) return false;
        }
        return true;
    }

    /** 이 형식이 (상위 클래스 사슬까지 포함해) 갖는 인터페이스 전부. exclude 는 건너뛴다(그 위도). 모르는 형식이 끼면 null. */
    private Set<String> interfaceClosure(Decl d0, Set<String> exclude) {
        Set<String> out = new java.util.LinkedHashSet<>();
        ArrayDeque<String> todo = new ArrayDeque<>();
        for (Decl d = d0; d != null; ) {
            todo.addAll(d.interfaces());
            if (d.superName() == null) break;
            Decl s = decl(d.superName());
            if (s == null) return null;
            d = s;
        }
        while (!todo.isEmpty()) {
            String i = todo.poll();
            if (exclude != null && exclude.contains(i)) continue;
            if (!out.add(i)) continue;
            Decl di = decl(i);
            if (di == null) return null;
            todo.addAll(di.interfaces());
        }
        return out;
    }

    Decl decl(String n) {
        if (decls.containsKey(n)) return decls.get(n);
        byte[] b = g.existing.bytesOf(n);
        // 껍데기 참조 틀(손 틀 포함): 실행 때의 클래스는 껍데기다 — 손 하위(NmsMappedRegistry 등)의 상위 사슬을 그것으로 푼다
        if (b == null && g.existing.refs().contains(n)) b = shells.get(n);
        Decl d = b == null ? null : read(b);
        decls.put(n, d);
        return d;
    }

    private static Decl read(byte[] b) {
        Object[] head = new Object[3];
        Map<String, Integer> methods = new HashMap<>();
        Map<String, Integer> fields = new HashMap<>();
        Set<String> stubs = new HashSet<>();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                head[0] = access;
                head[1] = superName;
                head[2] = interfaces == null ? List.of() : List.of(interfaces);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                fields.put(name + descriptor, access);
                return null;
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                String key = name + descriptor;
                methods.put(key, access);
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public org.objectweb.asm.AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                        if (descriptor.equals(UNLINKED)) {
                            methods.remove(key);
                            stubs.add(key);
                        }
                        return null;
                    }
                };
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        @SuppressWarnings("unchecked") List<String> itfs = (List<String>) head[2];
        return new Decl((Integer) head[0], (String) head[1], itfs, methods, fields, stubs);
    }

    private void count(String kind) { added.merge(kind, 1, Integer::sum); }

    private void skip(String why, String what) {
        notAdded.merge(why, 1, Integer::sum);
        notAddedList.computeIfAbsent(why, k -> new ArrayList<>()).add(what);
    }

    String summary() {
        int sum = added.values().stream().mapToInt(Integer::intValue).sum();
        return "merged " + mergedClasses + " existing classes (+" + sum + " members " + added + "), " + completeClasses + " already complete, "
                + outsideOverlay.size() + " outside the compat jar; not added " + notAdded;
    }

    void report(StringBuilder sb) {
        sb.append("\n## merged into existing classes (T-261)\n").append(summary()).append("\n");
        sb.append("\n### narrowing bridges (T-264 P3) (").append(bridges.size()).append(")\n");
        for (String x : bridges) sb.append(x).append('\n');
        sb.append("\n### compiler bridges (T-264 P3) (").append(compilerBridges.size()).append(")\n");
        for (String x : compilerBridges) sb.append(x).append('\n');
        sb.append("\n### outside the compat jar (").append(outsideOverlay.size()).append(")\n");
        for (String x : outsideOverlay) sb.append(x).append('\n');
        notAddedList.forEach((k, v) -> {
            sb.append("\n### not added: ").append(k).append(" (").append(v.size()).append(")\n");
            for (String x : v) sb.append(x).append('\n');
        });
    }
}
