// 몸통 복사(2026-12-05 도미니코 "원칙 일부 완화"): 아직 던지는 껍데기 메서드 가운데, Paper 몸통이 부르는 메서드·읽고 쓰는 필드·쓰는 클래스가
// shim 세계에서 전부 살아 있는 것만 Paper 서버 jar(Mojang 이름, 개발자 캐시)의 바이트코드를 그대로 옮겨 진짜 몸통으로 만든다.
// - 빌드 때만 돈다(generateFullShells). 저장소에는 아무 이름·몸통도 커밋하지 않는다 — 몸통은 캐시의 Paper jar 에서 매번 읽는다.
// - Paper 몸통을 쓴다: Paper 가 바닐라를 고친 곳은 Paper 동작(호환 면은 Paper), 같은 곳은 바닐라 동작 그대로.
// - "살아 있다" = 던지는 껍데기(@NmsShellMember)가 아님: 손 shim·T-262 채움·연결 줄·JDK·라이브러리, 그리고 이번에 복사되는 다른 메서드(고정점).
// - 필드: 정적은 값이 있는 것만. 인스턴스 필드는 객체가 바닐라 생성자로만 만들어지는 클래스의 것만(손 shim 이 ShimCtor 로 감싸 만드는
//   클래스·그 조상의 필드는 비어 있으므로 안 된다). 필드 리다이렉트 거울은 안 된다.
// - 람다는 같은 클래스의 합성 몸통(lambda$…)도 같이 옮기되 손 shim 의 javac 람다와 이름이 겹치지 않게 lambda$copy$… 로 바꾼다.
// - 한 번 걸러진 메서드에 기대는 메서드도 걸러진다(가장 큰 고정점: 서로 부르는 메서드도 함께 살아남는다).
// 설계·규칙: docs/feature-parity/context-notes/2026-12-05-body-copies.md
package org.domi.furnace.compat.shimgen;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.AnnotationVisitor;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.MultiANewArrayInsnNode;
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.TypeInsnNode;

final class BodyCopies {
    /** Paper 서버 jar(캐시 work/paper-server-mojmap.jar) 경로 — 없으면 복사하지 않는다. */
    static final String PAPER_JAR_PROP = "furnace.copies.paperJar";
    /** true 면 복사를 끈다(-PnoBodyCopies). */
    static final String OFF_PROP = "furnace.copies.off";
    static final String LAMBDA_PREFIX = "lambda$";
    static final String COPY_LAMBDA_PREFIX = "lambda$copy$";
    private static final String SHIM_CTOR = "Lorg/domi/furnace/compat/nms/ShimCtor;";

    record Key(String owner, String name, String desc) {
        String id() { return owner + "#" + name + desc; }
    }

    /** 한 클래스의 shim 세계 모습: 생성 결과(껍데기·합친 손 shim)가 먼저, 없으면 호환 계층·라이브러리·JDK. */
    private static final class Model {
        String name;
        int access;
        String superName;
        List<String> interfaces = List.of();
        boolean inOut;          // 생성 결과에 있다(껍데기 또는 합친 손 shim)
        boolean generated;      // 껍데기(서명표에서 만든 클래스)
        boolean hand;           // 호환 계층 손 shim(합쳤든 안 합쳤든)
        boolean library;        // JDK·라이브러리(살아 있다고 본다)
        boolean initTrap;       // 클래스 초기화가 던진다
        boolean shimCtor;       // ShimCtor 생성자가 있다(감싸개 — 서버 객체를 감싸 만든다)
        final Map<String, Integer> methods = new HashMap<>();      // 이름+서술자 → 접근
        final Set<String> shellMethods = new HashSet<>();          // @NmsShellMember 메서드
        final Map<String, Integer> fields = new HashMap<>();       // 이름:서술자 → 접근
        final Set<String> shellFields = new HashSet<>();
    }

    /** 몸통 하나를 읽어 얻은 조건. */
    private static final class Deps {
        String dead;                                     // null 이 아니면 곧바로 못 씀(이유)
        String deadOn;                                   // 막은 멤버(보고용)
        final Set<Key> needs = new LinkedHashSet<>();    // 살아 남아야 하는 다른 후보(복사될 메서드)
        final Set<String> needCtorsOf = new LinkedHashSet<>();   // 생성자가 전부 살아 있어야 하는 클래스(인스턴스 필드)
        final Set<Key> lambdas = new LinkedHashSet<>();  // 같이 옮길 합성 람다 몸통

        void dead(String why, String on) {
            if (dead == null) {
                dead = why;
                deadOn = on;
            }
        }
    }

    private final FullShells g;
    private final Map<String, byte[]> out;
    private final ZipFile paper;
    private final Map<String, Model> models = new HashMap<>();
    private final Map<String, ClassNode> paperNodes = new HashMap<>();
    private final Set<String> mirrors = new HashSet<>();
    private final Set<String> handAncestors = new HashSet<>();
    private final Map<Key, Deps> deps = new HashMap<>();
    private final Set<Key> alive = new LinkedHashSet<>();
    private final Map<Key, String> removedWhy = new HashMap<>();
    private final Map<Key, String> removedOn = new HashMap<>();
    /** 결과: 클래스 → 옮긴 메서드(람다 포함). */
    final Map<String, List<Key>> copied = new TreeMap<>();
    int copiedShells;
    int copiedMerged;
    int copiedLambdas;
    int candidates;
    int paperDiffers;

    private BodyCopies(FullShells g, Map<String, byte[]> out, ZipFile paper) {
        this.g = g;
        this.out = out;
        this.paper = paper;
        for (RedirectFieldChecks.Redirect r : g.existing.redirects()) mirrors.add(r.decl() + "." + r.name() + ":" + r.desc());
    }

    /** 설정이 있으면 out 의 껍데기 몸통을 Paper 몸통으로 바꾼다. 돌려준 것은 보고용(안 돌았으면 null). */
    static BodyCopies apply(FullShells g, Map<String, byte[]> out) throws IOException {
        if (Boolean.getBoolean(OFF_PROP)) return null;
        String jar = System.getProperty(PAPER_JAR_PROP, "");
        if (jar.isBlank()) return null;
        Path p = Path.of(jar);
        if (!Files.isRegularFile(p)) {
            throw new IllegalStateException("body copies need the Mojang-named Paper server jar " + p + " - run tools/compat/sig-tables.sh (or build with -PnoBodyCopies=true)");
        }
        return apply(g, out, p);
    }

    /** Paper 서버 jar 를 직접 주는 꼴(시험용). */
    static BodyCopies apply(FullShells g, Map<String, byte[]> out, Path paperJar) throws IOException {
        try (ZipFile z = new ZipFile(paperJar.toFile())) {
            BodyCopies c = new BodyCopies(g, out, z);
            c.run();
            return c;
        }
    }

    // ───────────────────────── 계획 ─────────────────────────

    private void run() {
        markHandAncestors();
        // 후보: 생성 결과에서 던지는 몸통을 가진 메서드(범위 NMS·Mojang 수학, 초기화 덫 없음, Paper 몸통 있음)
        for (String n : out.keySet()) {
            if (!copyScope(n)) continue;
            Model m = model(n);
            if (m == null || m.initTrap || hierarchyDiffers(n)) continue;
            boolean isEnum = (m.access & Opcodes.ACC_ENUM) != 0;
            for (String k : m.shellMethods) {
                int acc = m.methods.get(k);
                if ((acc & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
                int p = k.indexOf('(');
                String name = k.substring(0, p);
                if (name.equals("<clinit>")) continue;
                if (isEnum && name.equals("<init>")) continue;   // 열거형 생성자는 상수 만들기 전용(FullShells.enumSupport)
                Key key = new Key(n, name, k.substring(p));
                if (paperMethod(key) == null) continue;
                String sub = overrideHole(key, acc);
                if (sub != null) {
                    removedWhy.put(key, "a Paper subclass overrides it but the shim subclass would inherit the copy");
                    removedOn.put(key, sub);
                    continue;
                }
                alive.add(key);
            }
        }
        candidates = alive.size();
        // 몸통 분석(람다는 발견되는 대로 후보에 더한다)
        ArrayDeque<Key> todo = new ArrayDeque<>(alive);
        while (!todo.isEmpty()) {
            Key k = todo.poll();
            if (deps.containsKey(k)) continue;
            Deps d = analyze(k);
            deps.put(k, d);
            for (Key l : d.lambdas) {
                if (!deps.containsKey(l)) {
                    alive.add(l);
                    todo.add(l);
                }
            }
        }
        fixpoint();
        // 결과: 람다는 살아남은 뿌리 메서드에서 닿는 것만
        Set<Key> emit = new LinkedHashSet<>();
        for (Key k : alive) if (!isLambda(k)) emit.add(k);
        ArrayDeque<Key> walk = new ArrayDeque<>(emit);
        while (!walk.isEmpty()) {
            for (Key l : deps.get(walk.poll()).lambdas) if (alive.contains(l) && emit.add(l)) walk.add(l);
        }
        for (Key k : emit) {
            copied.computeIfAbsent(k.owner(), x -> new ArrayList<>()).add(k);
            if (isLambda(k)) copiedLambdas++;
            else if (g.shells.contains(k.owner())) copiedShells++;
            else copiedMerged++;
        }
        rewrite();
    }

    /**
     * 덮어쓰기 구멍: Paper 에서 하위 클래스 S 가 이 메서드를 덮어쓰는데 shim 의 S 는 선언하지 않으면(합치기가 "상위로 풀린다"며 건너뜀 등)
     * 복사하는 순간 S 객체가 상위 몸통을 타게 된다(지금은 던짐 → 복사 뒤엔 다른 답). 그런 S 이름(없으면 null).
     */
    private String overrideHole(Key k, int acc) {
        if (k.name().equals("<init>") || (acc & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) != 0) return null;
        if (paperSubs == null) {
            paperSubs = new HashMap<>();
            for (var c : g.paper.classes().values()) {
                if (c.superName() != null) paperSubs.computeIfAbsent(c.superName(), x -> new ArrayList<>()).add(c.name());
                for (String i : c.interfaces()) paperSubs.computeIfAbsent(i, x -> new ArrayList<>()).add(c.name());
            }
        }
        String key = k.name() + k.desc();
        ArrayDeque<String> todo = new ArrayDeque<>(paperSubs.getOrDefault(k.owner(), List.of()));
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String sub = todo.poll();
            if (!seen.add(sub)) continue;
            boolean declares = false;
            for (var m : g.paper.members(sub)) {
                if (m.kind() == 'M' && (m.name() + m.desc()).equals(key) && (m.access() & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) { declares = true; break; }
            }
            Model sm = model(sub);
            if (declares) {
                if (sm != null && !sm.methods.containsKey(key)) return sub;
                continue;   // 그 아래는 S 가 정한다
            }
            todo.addAll(paperSubs.getOrDefault(sub, List.of()));
        }
        return null;
    }

    private Map<String, List<String>> paperSubs;

    /** 복사 범위: NMS 와 바닐라 jar 의 Mojang 수학. CraftBukkit 은 T-264 계층 규칙(살아 있는 API 기록 등)을 따로 거치므로 넣지 않는다. */
    private static boolean copyScope(String n) {
        return n.startsWith("net/minecraft/") || n.startsWith("com/mojang/math/");
    }

    private static boolean isLambda(Key k) { return k.name().startsWith(LAMBDA_PREFIX); }

    /** 손 shim(호환 계층의 범위 클래스)이 상위로 두는 생성 클래스 — 그 객체는 ShimCtor 로 만들어져 필드가 비어 있을 수 있다. */
    private void markHandAncestors() {
        for (String n : g.existing.dirClasses()) {
            if (!g.scope.containsKey(n) && !copyScope(n)) continue;
            Model m = model(n);
            for (String s = m == null ? null : m.superName; s != null; ) {
                Model sm = model(s);
                if (sm == null) break;
                if (sm.generated) handAncestors.add(s);
                s = sm.superName;
            }
        }
    }

    private void fixpoint() {
        Map<Key, List<Key>> dependents = new HashMap<>();
        Map<String, List<Key>> ctorDependents = new HashMap<>();
        ArrayDeque<Key> removed = new ArrayDeque<>();
        for (Key k : List.copyOf(alive)) {
            Deps d = deps.get(k);
            if (d.dead != null) {
                remove(k, d.dead, d.deadOn, removed);
                continue;
            }
            for (Key n : d.needs) dependents.computeIfAbsent(n, x -> new ArrayList<>()).add(k);
            for (Key n : d.lambdas) dependents.computeIfAbsent(n, x -> new ArrayList<>()).add(k);
            for (String c : d.needCtorsOf) ctorDependents.computeIfAbsent(c, x -> new ArrayList<>()).add(k);
        }
        // 필요하다고 적었지만 애초에 후보가 아닌 것(없는 멤버)은 분석이 이미 dead 로 만든다. 여기서는 사라지는 것을 퍼뜨린다.
        Set<String> deadCtorClasses = new HashSet<>();
        while (!removed.isEmpty()) {
            Key r = removed.poll();
            for (Key d : dependents.getOrDefault(r, List.of())) {
                if (alive.contains(d)) remove(d, "needs a member that was not copied", r.id(), removed);
            }
            if (r.name().equals("<init>") && deadCtorClasses.add(r.owner())) {
                for (Key d : ctorDependents.getOrDefault(r.owner(), List.of())) {
                    if (alive.contains(d)) remove(d, "reads an instance field of a class whose constructor was not copied", r.id(), removed);
                }
            }
        }
    }

    private void remove(Key k, String why, String on, ArrayDeque<Key> removed) {
        if (!alive.remove(k)) return;
        removedWhy.put(k, why);
        if (on != null) removedOn.put(k, on);
        removed.add(k);
    }

    // ───────────────────────── 몸통 분석 ─────────────────────────

    private Deps analyze(Key k) {
        Deps d = new Deps();
        MethodNode mn = paperMethod(k);
        if (mn == null) {
            d.dead("no Paper body", k.id());
            return d;
        }
        if (!sameAsVanilla(k, mn)) paperDiffers++;
        for (TryCatchBlockNode tc : mn.tryCatchBlocks) if (tc.type != null) needClass(d, tc.type);
        for (AbstractInsnNode in : mn.instructions) {
            if (d.dead != null) break;
            switch (in) {
                case MethodInsnNode mi -> method(d, k, mi.getOpcode(), mi.owner, mi.name, mi.desc);
                case FieldInsnNode fi -> field(d, k, fi.getOpcode(), fi.owner, fi.name, fi.desc);
                case TypeInsnNode ti -> {
                    needClass(d, ti.desc);
                    if (ti.getOpcode() == Opcodes.NEW) needInit(d, ti.desc);
                }
                case MultiANewArrayInsnNode ma -> needClass(d, ma.desc);
                case LdcInsnNode ld -> {
                    if (ld.cst instanceof Type t) needClass(d, t.getSort() == Type.METHOD ? null : t.getDescriptor());
                    else if (ld.cst instanceof Handle h) handle(d, k, h);
                    else if (!(ld.cst instanceof String || ld.cst instanceof Number)) d.dead("ldc constant dynamic or handle kind", k.id());
                }
                case InvokeDynamicInsnNode id -> indy(d, k, id);
                case FrameNode fr -> {
                    for (List<Object> l : java.util.Arrays.asList(fr.local, fr.stack)) {
                        if (l == null) continue;
                        for (Object o : l) if (o instanceof String s) needClass(d, s);
                    }
                }
                default -> { }
            }
        }
        return d;
    }

    /** 프로세스·JVM 전역을 바꾸는 JDK 호출(복사 몸통이 서버를 끄거나 전역 상태를 바꾸지 않게 — Furnace 가 직접 다룬다). */
    static final Set<String> DENIED = Set.of(
            "java/lang/System#exit", "java/lang/Runtime#exit", "java/lang/Runtime#halt", "java/lang/Runtime#addShutdownHook", "java/lang/Runtime#removeShutdownHook",
            "java/lang/System#setOut", "java/lang/System#setErr", "java/lang/System#setIn", "java/lang/System#setProperty", "java/lang/System#clearProperty",
            "java/lang/System#setProperties", "java/lang/System#setSecurityManager", "java/lang/System#load", "java/lang/System#loadLibrary",
            "java/lang/Runtime#load", "java/lang/Runtime#loadLibrary", "java/lang/Runtime#exec", "java/lang/ProcessBuilder#start", "java/lang/Thread#stop");

    private void method(Deps d, Key self, int op, String owner, String name, String desc) {
        if (DENIED.contains(owner + "#" + name)) {
            d.dead("process-wide JDK call", owner + "#" + name);
            return;
        }
        if (owner.startsWith("[")) {
            needClass(d, owner);   // 배열의 clone 등 — Object 멤버
            return;
        }
        if (!needClass(d, owner)) return;
        for (Type t : Type.getArgumentTypes(desc)) if (!needType(d, t)) return;
        if (!needType(d, Type.getReturnType(desc))) return;
        if (owner.equals(self.owner()) && name.startsWith(LAMBDA_PREFIX)) {
            Key l = new Key(owner, name, desc);
            if (paperMethod(l) == null) d.dead("missing lambda body", l.id());
            else d.lambdas.add(l);
            return;
        }
        Found f = resolveMethod(owner, name, desc, op == Opcodes.INVOKESPECIAL && !name.equals("<init>") ? false : op != Opcodes.INVOKESPECIAL);
        if (f == null) {
            d.dead("calls a member missing from the shim world", owner + "#" + name + desc);
            return;
        }
        if ((f.access & Opcodes.ACC_PRIVATE) != 0 && !f.owner.equals(self.owner())) {
            d.dead("private member of another class (no nest attributes in shells)", f.owner + "#" + name + desc);
            return;
        }
        if (op == Opcodes.INVOKESTATIC && f.model.initTrap) {
            d.dead("class initialization throws", f.owner);
            return;
        }
        live(d, f, name, desc);
    }

    private void live(Deps d, Found f, String name, String desc) {
        if (f.model.library) return;
        if ((f.access & Opcodes.ACC_ABSTRACT) != 0) return;   // 받는 쪽 구현이 정한다(껍데기면 그쪽이 던진다)
        if (!f.model.shellMethods.contains(name + desc)) return;
        Key t = new Key(f.owner, name, desc);
        if (!deps.containsKey(t) && !alive.contains(t)) {
            d.dead("calls a throwing shell member", t.id());
            return;
        }
        d.needs.add(t);
    }

    private void field(Deps d, Key self, int op, String owner, String name, String desc) {
        if (!needClass(d, owner) || !needType(d, Type.getType(desc))) return;
        boolean isStatic = op == Opcodes.GETSTATIC || op == Opcodes.PUTSTATIC;
        FoundField f = resolveField(owner, name, desc);
        String what = owner + "." + name + ":" + desc;
        if (f == null) {
            d.dead("field missing from the shim world", what);
            return;
        }
        if ((f.access & Opcodes.ACC_PRIVATE) != 0 && !f.owner.equals(self.owner())) {
            d.dead("private field of another class (no nest attributes in shells)", what);
            return;
        }
        if (((f.access & Opcodes.ACC_STATIC) != 0) != isStatic) {
            d.dead("field static-ness differs from Paper", what);
            return;
        }
        Model m = f.model;
        if (m.library) return;
        if (isStatic) {
            if (m.initTrap) d.dead("class initialization throws", f.owner);
            else if (m.shellFields.contains(name + ":" + desc)) d.dead("static field without a value", f.owner + "." + name + ":" + desc);
            return;
        }
        if (mirrors.contains(f.owner + "." + name + ":" + desc)) {
            d.dead("field redirect mirror (the value lives on the server object)", f.owner + "." + name + ":" + desc);
            return;
        }
        if (m.generated) {
            if (handAncestors.contains(f.owner)) {
                d.dead("instance field of a class hand shims extend (wrapper objects leave it empty)", f.owner + "." + name + ":" + desc);
                return;
            }
            d.needCtorsOf.add(f.owner);
            for (String k : m.shellMethods) {
                if (!k.startsWith("<init>(") || k.startsWith("<init>(" + SHIM_CTOR)) continue;
                Key c = new Key(f.owner, "<init>", k.substring(6));
                if (!alive.contains(c) && !deps.containsKey(c)) {
                    d.dead("instance field of a class whose constructor cannot be copied", c.id());
                    return;
                }
                d.needs.add(c);
            }
            return;
        }
        // 손 shim: 손으로 선언한 필드만(합치기는 인스턴스 필드를 더하지 않는다), 감싸개 클래스(ShimCtor) 는 안 된다
        if (m.shimCtor) d.dead("instance field of a wrapper hand shim", f.owner + "." + name + ":" + desc);
        else if (m.shellFields.contains(name + ":" + desc)) d.dead("instance field without a value", f.owner + "." + name + ":" + desc);
    }

    private void indy(Deps d, Key self, InvokeDynamicInsnNode id) {
        String bsm = id.bsm.getOwner();
        for (Type t : Type.getArgumentTypes(id.desc)) if (!needType(d, t)) return;
        if (!needType(d, Type.getReturnType(id.desc))) return;
        switch (bsm) {
            case "java/lang/invoke/StringConcatFactory" -> { }
            case "java/lang/invoke/LambdaMetafactory" -> {
                for (Object a : id.bsmArgs) {
                    if (a instanceof Handle h) handle(d, self, h);
                    else if (a instanceof Type t) {
                        if (t.getSort() == Type.METHOD) {
                            for (Type x : t.getArgumentTypes()) if (!needType(d, x)) return;
                            if (!needType(d, t.getReturnType())) return;
                        } else needClass(d, t.getDescriptor());
                    }
                }
            }
            case "java/lang/runtime/SwitchBootstraps" -> {
                for (Object a : id.bsmArgs) {
                    if (a instanceof Type t) needClass(d, t.getDescriptor());
                    else if (!(a instanceof String || a instanceof Integer)) d.dead("switch bootstrap argument kind", self.id());
                }
            }
            default -> d.dead("invokedynamic bootstrap not supported", bsm + "#" + id.bsm.getName());
        }
    }

    private void handle(Deps d, Key self, Handle h) {
        int tag = h.getTag();
        if (tag >= Opcodes.H_GETFIELD && tag <= Opcodes.H_PUTSTATIC) {
            d.dead("field handle", h.getOwner() + "." + h.getName());
            return;
        }
        int op = switch (tag) {
            case Opcodes.H_INVOKESTATIC -> Opcodes.INVOKESTATIC;
            case Opcodes.H_INVOKESPECIAL, Opcodes.H_NEWINVOKESPECIAL -> Opcodes.INVOKESPECIAL;
            case Opcodes.H_INVOKEINTERFACE -> Opcodes.INVOKEINTERFACE;
            default -> Opcodes.INVOKEVIRTUAL;
        };
        if (tag == Opcodes.H_NEWINVOKESPECIAL) needInit(d, "L" + h.getOwner() + ";");
        method(d, self, op, h.getOwner(), h.getName(), h.getDesc());
    }

    /** NEW C: C 의 클래스 초기화가 던지면 안 된다. */
    private void needInit(Deps d, String internal) {
        Model m = model(internal.startsWith("L") ? internal.substring(1, internal.length() - 1) : internal);
        if (m != null && m.initTrap) d.dead("class initialization throws", m.name);
    }

    private boolean needType(Deps d, Type t) {
        if (t.getSort() == Type.ARRAY) t = t.getElementType();
        if (t.getSort() != Type.OBJECT) return true;
        return needClass(d, t.getInternalName());
    }

    /** 이름(내부 이름·서술자·배열)이 가리키는 클래스가 shim 세계에 있어야 한다. */
    private boolean needClass(Deps d, String n) {
        if (n == null) return true;
        if (n.startsWith("[")) {
            Type t = Type.getType(n).getElementType();
            if (t.getSort() != Type.OBJECT) return true;
            n = t.getInternalName();
        } else if (n.startsWith("L") && n.endsWith(";")) {
            n = n.substring(1, n.length() - 1);
        }
        if (model(n) == null) {
            d.dead("class missing from the shim world", n);
            return false;
        }
        if (hierarchyDiffers(n)) {
            d.dead("class hierarchy differs from Paper (the verifier would reject the copy)", n);
            return false;
        }
        return true;
    }

    private final Map<String, Boolean> hierarchyDiff = new HashMap<>();

    /**
     * shim 의 상위 클래스 사슬이 Paper 와 다른가(손 shim 이 상위를 바꾼 곳). 복사 몸통의 프레임·생성자 호출은 Paper 사슬을 가정하므로
     * 다르면 검증기가 클래스 전체를 거절한다(VerifyError — 한 메서드 때문에 클래스의 모든 멤버가 죽는다). 인터페이스는 검증기가 보지 않는다.
     */
    private boolean hierarchyDiffers(String n) {
        Boolean c = hierarchyDiff.get(n);
        if (c != null) return c;
        boolean diff = false;
        String s = n;
        while (s != null) {
            Model m = model(s);
            if (m == null || m.library) break;
            var pc = g.paper.classes().get(s);
            if (pc == null) break;   // Paper 표 밖(호환 계층 전용 등) — 그 위는 비교할 것이 없다
            if (!java.util.Objects.equals(pc.superName(), m.superName)) {
                diff = true;
                break;
            }
            s = m.superName;
        }
        hierarchyDiff.put(n, diff);
        return diff;
    }

    // ───────────────────────── 해석(JVM 규칙을 줄인 것) ─────────────────────────

    private record Found(String owner, int access, Model model) {}

    private record FoundField(String owner, int access, Model model) {}

    /** 메서드 해석: 클래스 사슬 먼저, 그다음 상위 인터페이스(구체 기본 메서드 우선). */
    private Found resolveMethod(String owner, String name, String desc, boolean virtual) {
        String key = name + desc;
        Model m0 = model(owner);
        if (m0 == null) return null;
        if (name.equals("<init>")) {
            Integer a = m0.methods.get(key);
            return a == null ? null : new Found(owner, a, m0);
        }
        List<String> itfs = new ArrayList<>();
        for (String s = owner; s != null; ) {
            Model m = model(s);
            if (m == null) return null;
            Integer a = m.methods.get(key);
            if (a != null) return new Found(s, a, m);
            itfs.addAll(m.interfaces);
            s = m.superName;
        }
        Found abs = null;
        ArrayDeque<String> todo = new ArrayDeque<>(itfs);
        Set<String> seen = new HashSet<>();
        while (!todo.isEmpty()) {
            String s = todo.poll();
            if (!seen.add(s)) continue;
            Model m = model(s);
            if (m == null) return null;
            Integer a = m.methods.get(key);
            if (a != null && (a & Opcodes.ACC_STATIC) == 0) {
                if ((a & Opcodes.ACC_ABSTRACT) == 0) return new Found(s, a, m);
                if (abs == null) abs = new Found(s, a, m);
            }
            todo.addAll(m.interfaces);
        }
        return abs;
    }

    /** 필드 해석: 자기 → 상위 인터페이스 → 상위 클래스. */
    private FoundField resolveField(String owner, String name, String desc) {
        String key = name + ":" + desc;
        Set<String> seen = new HashSet<>();
        for (String s = owner; s != null; ) {
            Model m = model(s);
            if (m == null) return null;
            Integer a = m.fields.get(key);
            if (a != null) return new FoundField(s, a, m);
            FoundField fi = fieldInInterfaces(m.interfaces, key, seen);
            if (fi != null) return fi;
            s = m.superName;
        }
        return null;
    }

    private FoundField fieldInInterfaces(List<String> itfs, String key, Set<String> seen) {
        for (String i : itfs) {
            if (!seen.add(i)) continue;
            Model m = model(i);
            if (m == null) continue;
            Integer a = m.fields.get(key);
            if (a != null) return new FoundField(i, a, m);
            FoundField f = fieldInInterfaces(m.interfaces, key, seen);
            if (f != null) return f;
        }
        return null;
    }

    private Model model(String n) {
        if (models.containsKey(n)) return models.get(n);
        byte[] b = out.get(n);
        boolean inOut = b != null;
        if (b == null) b = g.existing.bytesOf(n);
        Model m = null;
        if (b != null) {
            m = read(b);
            m.inOut = inOut;
            m.generated = g.shells.contains(n);
            m.hand = !m.generated && g.existing.has(n);
            m.library = !m.generated && !m.hand;
        }
        models.put(n, m);
        return m;
    }

    private static Model read(byte[] b) {
        Model m = new Model();
        new ClassReader(b).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                m.name = name;
                m.access = access;
                m.superName = superName;
                m.interfaces = interfaces == null ? List.of() : List.of(interfaces);
            }

            @Override
            public AnnotationVisitor visitAnnotation(String descriptor, boolean visible) {
                if (!descriptor.equals(FullShells.SHELL_MEMBER)) return null;
                return new AnnotationVisitor(Opcodes.ASM9) {
                    @Override
                    public void visit(String name, Object value) {
                        if (name.equals("initTrap") && Boolean.TRUE.equals(value)) m.initTrap = true;
                    }
                };
            }

            @Override
            public FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                String k = name + ":" + descriptor;
                m.fields.put(k, access);
                return new FieldVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                        if (desc.equals(FullShells.SHELL_MEMBER)) m.shellFields.add(k);
                        return null;
                    }
                };
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                String k = name + descriptor;
                m.methods.put(k, access);
                if (name.equals("<init>") && descriptor.startsWith("(" + SHIM_CTOR)) m.shimCtor = true;
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public AnnotationVisitor visitAnnotation(String desc, boolean visible) {
                        if (desc.equals(FullShells.SHELL_MEMBER)) m.shellMethods.add(k);
                        return null;
                    }
                };
            }
        }, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        return m;
    }

    // ───────────────────────── Paper 몸통 ─────────────────────────

    private MethodNode paperMethod(Key k) {
        ClassNode cn = paperNode(k.owner());
        if (cn == null) return null;
        for (MethodNode mn : cn.methods) {
            if (mn.name.equals(k.name()) && mn.desc.equals(k.desc())) return mn.instructions.size() == 0 ? null : mn;
        }
        return null;
    }

    private ClassNode paperNode(String n) {
        if (paperNodes.containsKey(n)) return paperNodes.get(n);
        ClassNode cn = null;
        ZipEntry e = paper.getEntry(n + ".class");
        if (e != null) {
            try (InputStream in = paper.getInputStream(e)) {
                cn = new ClassNode();
                new ClassReader(in.readAllBytes()).accept(cn, ClassReader.SKIP_DEBUG);
            } catch (IOException x) {
                throw new java.io.UncheckedIOException(x);
            }
        }
        paperNodes.put(n, cn);
        return cn;
    }

    /** 보고용: 같은 이름의 바닐라 몸통(서명표 해시)이 없으므로 Paper 만의 클래스 이름 공간(org/bukkit·io/papermc 참조)을 쓰는지로만 가른다. */
    private static boolean sameAsVanilla(Key k, MethodNode mn) {
        for (AbstractInsnNode in : mn.instructions) {
            String o = switch (in) {
                case MethodInsnNode mi -> mi.owner;
                case FieldInsnNode fi -> fi.owner;
                case TypeInsnNode ti -> ti.desc;
                default -> null;
            };
            if (o != null && (o.startsWith("org/bukkit/") || o.startsWith("io/papermc/") || o.startsWith("com/destroystokyo/"))) return false;
        }
        return true;
    }

    // ───────────────────────── 쓰기 ─────────────────────────

    private void rewrite() {
        for (var e : copied.entrySet()) {
            String n = e.getKey();
            Map<String, Key> want = new HashMap<>();
            List<Key> lambdas = new ArrayList<>();
            for (Key k : e.getValue()) {
                if (isLambda(k)) lambdas.add(k);
                else want.put(k.name() + k.desc(), k);
            }
            ClassReader cr = new ClassReader(out.get(n));
            ClassWriter cw = new ClassWriter(cr, 0);
            cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                    Key k = want.get(name + descriptor);
                    if (k == null) return super.visitMethod(access, name, descriptor, signature, exceptions);
                    MethodVisitor mv = cv.visitMethod(access, name, descriptor, signature, exceptions);
                    emit(mv, n, paperMethod(k));
                    return null;   // 던지는 몸통·@NmsShellMember 는 버린다
                }

                @Override
                public void visitEnd() {
                    for (Key l : lambdas) {
                        MethodNode mn = paperMethod(l);
                        MethodVisitor mv = cv.visitMethod(mn.access, rename(l.name()), mn.desc, mn.signature, null);
                        emit(mv, n, mn);
                    }
                    super.visitEnd();
                }
            }, 0);
            out.put(n, cw.toByteArray());
            int[] st = g.classStats.get(n);
            int roots = want.size();
            if (st != null) {
                st[0] -= roots;
                st[1] += roots;
            }
            if (g.shells.contains(n)) {
                g.shellMembers -= roots;
                g.liveMembers += roots;
            }
        }
    }

    /** 껍데기 jar 안 목록(이름 들어감 — 빌드 결과에만): 옮긴 뿌리 메서드 "클래스#이름서술자". 대조 시험(FillParityTest)이 읽는다. */
    static final String INDEX = "META-INF/furnace/full-shells/body-copies.txt";

    String index() {
        StringBuilder sb = new StringBuilder();
        for (var e : copied.entrySet()) for (Key k : e.getValue()) if (!isLambda(k)) sb.append(k.id()).append('\n');
        return sb.toString();
    }

    static String rename(String lambda) { return COPY_LAMBDA_PREFIX + lambda.substring(LAMBDA_PREFIX.length()); }

    /** Paper 몸통을 그대로(프레임 포함, 디버그 정보 없이) 쓴다. 같은 클래스의 합성 람다 이름만 바꾼다. */
    private static void emit(MethodVisitor mv, String owner, MethodNode mn) {
        MethodNode copy = new MethodNode(Opcodes.ASM9, mn.access, mn.name, mn.desc, mn.signature, null);
        mn.accept(new MethodVisitor(Opcodes.ASM9, copy) {
            @Override
            public void visitMethodInsn(int opcode, String o, String name, String descriptor, boolean isInterface) {
                super.visitMethodInsn(opcode, o, o.equals(owner) && name.startsWith(LAMBDA_PREFIX) ? rename(name) : name, descriptor, isInterface);
            }

            @Override
            public void visitInvokeDynamicInsn(String name, String descriptor, Handle bsm, Object... args) {
                Object[] a = args.clone();
                for (int i = 0; i < a.length; i++) {
                    if (a[i] instanceof Handle h && h.getOwner().equals(owner) && h.getName().startsWith(LAMBDA_PREFIX)) {
                        a[i] = new Handle(h.getTag(), h.getOwner(), rename(h.getName()), h.getDesc(), h.isInterface());
                    }
                }
                super.visitInvokeDynamicInsn(name, descriptor, bsm, a);
            }
        });
        mv.visitCode();
        copy.instructions.accept(mv);
        for (TryCatchBlockNode tc : copy.tryCatchBlocks) tc.accept(mv);
        mv.visitMaxs(copy.maxStack, copy.maxLocals);
        mv.visitEnd();
    }

    // ───────────────────────── 보고 ─────────────────────────

    String summary() {
        return "body copies: " + (copiedShells + copiedMerged) + " methods (" + copiedShells + " in shells, " + copiedMerged + " merged into hand shims, "
                + copiedLambdas + " lambda bodies) of " + candidates + " throwing candidates; " + paperDiffers + " analysed bodies use Paper-only API";
    }

    /** 보고서 절 + 빌드 폴더의 목록(이름 들어감 — 커밋하지 않는다). */
    void report(StringBuilder rep, Path dir) throws IOException {
        Map<String, Integer> why = new TreeMap<>();
        Map<String, Integer> blockers = new HashMap<>();
        for (var e : removedWhy.entrySet()) {
            if (isLambda(e.getKey())) continue;
            why.merge(e.getValue(), 1, Integer::sum);
            String on = removedOn.get(e.getKey());
            if (on != null) blockers.merge(e.getValue() + "\t" + on, 1, Integer::sum);
        }
        rep.append("\n## body copies (Paper bodies copied at build time)\n").append(summary()).append("\n\n| reason a candidate was not copied | count |\n|---|---:|\n");
        why.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(x -> rep.append("| ").append(x.getKey()).append(" | ").append(x.getValue()).append(" |\n"));
        Files.createDirectories(dir);
        StringBuilder list = new StringBuilder("# body copies — copied members (build output only, never commit: Mojang names)\n");
        for (var e : copied.entrySet()) for (Key k : e.getValue()) list.append(k.id()).append('\n');
        Files.writeString(dir.resolve("body-copies.txt"), list.toString(), StandardCharsets.UTF_8);
        StringBuilder bl = new StringBuilder("# count\treason\tblocking member (direct cause) — build output only, never commit\n");
        blockers.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(2000)
                .forEach(x -> bl.append(x.getValue()).append('\t').append(x.getKey()).append('\n'));
        Files.writeString(dir.resolve("body-copies-blockers.tsv"), bl.toString(), StandardCharsets.UTF_8);
    }
}
