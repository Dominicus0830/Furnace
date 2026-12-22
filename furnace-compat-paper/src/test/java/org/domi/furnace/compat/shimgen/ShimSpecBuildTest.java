package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 실제 빌드 대조(T-229·T-232): 생성기가 만들거나 합친 클래스의 컴파일 결과가 잠금 파일(= 바닐라·Paper 선언)과 같고, 명세 멤버가 그 서술자·접근으로 있으며,
 * 소유 검사 줄(read=owner·write)은 몸통 첫 호출이 소유 규칙이고, 생성 몸통에 리플렉션·invokedynamic 이 없다. 잠금 파일이 서명표와 같은지는
 * CI vanilla-gates 의 shimLockCheck 가 본다(서명표가 필요해서).
 */
class ShimSpecBuildTest {

    static final int CLASS_MASK = Opcodes.ACC_PUBLIC | Opcodes.ACC_FINAL | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT | Opcodes.ACC_ENUM
            | Opcodes.ACC_ANNOTATION;
    static final int INNER_MASK = CLASS_MASK | Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED | Opcodes.ACC_STATIC;
    static final int MEMBER_MASK = Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL
            | Opcodes.ACC_ABSTRACT | Opcodes.ACC_VARARGS | Opcodes.ACC_SYNCHRONIZED | Opcodes.ACC_ENUM | Opcodes.ACC_VOLATILE | Opcodes.ACC_TRANSIENT;

    record Compiled(int access, int innerAccess, String superName, List<String> interfaces, String signature,
                    Map<String, Integer> members, Map<String, List<String>> firstCalls, Map<String, List<String>> badInsns) {}

    static Compiled read(String internalName) throws IOException {
        try (InputStream in = ShimSpecBuildTest.class.getClassLoader().getResourceAsStream(internalName + ".class")) {
            assertNotNull(in, "컴파일된 클래스가 없다: " + internalName);
            return read(internalName, in.readAllBytes());
        }
    }

    /**
     * read=owner·write 줄이면 컴파일된 몸통의 첫 호출이 소유 규칙(owner.read·write)인지 — 생성 몸통이든 손 몸통(@hand·@fast)이든 같은 규칙.
     * 문제 글, 맞거나 검사 종류가 아니면 null. ShimGeneratorTest 가 합성 손 조각으로 이 함수를 직접 돌린다.
     */
    static String ownerCheckProblem(Compiled got, String n, String key, ShimSpec.Cls sc, ShimSpec.Member sm) {
        if (sm.kind() == null || !sm.kind().checked()) return null;
        String want0 = sc.owner().replace('.', '/') + "." + (sm.kind() == ShimSpec.Kind.WRITE ? "write" : "read");
        List<String> c = got.firstCalls().get(key);
        if (c == null || c.isEmpty() || !c.get(0).equals(want0)) return n + ": " + key + " 의 첫 호출이 소유 검사(" + want0 + ")가 아니다: " + c;
        return null;
    }

    /**
     * 필드 리다이렉트(=&gt; 줄, PR C·D): 손·패킷 shim 을 포함한 모든 명세 클래스에서 shim 이 그 필드의 거울을 Paper 와 같은 접근으로 선언하고,
     * 하위 shim 이 가리지 않고, 접근자가 명세대로이며, 색인 줄 수가 리다이렉트 줄 수와 같다.
     */
    @Test
    void redirectAccessorsMatchTheSpec() throws IOException {
        ShimLock lock = lock();
        ShimSpec spec = ShimSpec.readDir(Path.of("src/shimspec"));
        List<String> problems = new ArrayList<>();
        int lines = 0;
        for (ShimSpec.Cls sc : spec.classes.values()) {
            String n = sc.name().replace('.', '/');
            for (ShimSpec.Member sm : sc.members()) {
                if (sm.body() != ShimSpec.Body.REDIRECT) continue;
                lines++;
                ShimLock.Member f = lock.members(n).stream().filter(x -> x.kind() == 'F' && x.name().equals(sm.name())
                        && (sm.desc() == null || sm.desc().equals(x.desc()))).findFirst().orElse(null);
                if (f == null) { problems.add(sm.where() + ": 잠금에 필드가 없다"); continue; }
                // 거울 필드(PR D): 손·패킷 shim 도 같은 이름·서술자·접근으로 선언해야 리플렉션이 Paper 와 같은 Field 를 받는다(생성·조각 클래스는 생성기가 낸다)
                Integer mirror = read(n).members().get("F " + f.name() + " " + f.desc());
                int want = f.access() & (Opcodes.ACC_PUBLIC | Opcodes.ACC_PROTECTED | Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL
                        | Opcodes.ACC_VOLATILE | Opcodes.ACC_TRANSIENT);
                // => bound 줄은 ref 틀이라 컴파일용 틀에 필드가 없다 — 진짜 저장소는 전체 껍데기(Paper 몸통 복사)가 갖는다
                boolean boundRef = ShimSpec.isBoundField(sm.target());
                if (mirror == null) {
                    if (!boundRef) problems.add(n + ": 리다이렉트 필드의 거울이 없다 " + f.name() + " (손 shim 이면 같은 모양으로 직접 선언)");
                } else if ((mirror & MEMBER_MASK) != want) problems.add(n + ": 거울 " + f.name() + " 의 접근 " + mirror + " != Paper " + want);
                String rp = redirectAccessorProblem(n, f, sc, sm);
                if (rp != null) problems.add(rp);
                // 하위 shim 이 같은 이름·서술자 필드를 선언하면 JVM 해석이 거기서 멈춰 접근자에 닿지 않는다(가림) — 잠금의 클래스 중 하위 클래스를 본다
                for (String c : lock.classes.keySet()) {
                    if (c.equals(n) || !subclassInLock(lock, c, n)) continue;
                    if (ShimSpecBuildTest.class.getClassLoader().getResource(c + ".class") == null) continue;
                    // 하위 필드도 리다이렉트면 해석이 하위 접근자에서 멈춘다 — Paper 에서도 하위 클래스로 부른 GETFIELD 는 하위 필드다(Squid.speed)
                    if (read(c).members().containsKey("F " + f.name() + " " + f.desc()) && !redirectsField(spec, c, f.name(), f.desc()))
                        problems.add(c + ": 리다이렉트 필드 " + n + "#" + f.name() + " 를 가린다");
                }
            }
        }
        try (InputStream in = ShimSpecBuildTest.class.getClassLoader().getResourceAsStream(ShimGenerator.FIELD_REDIRECTS_INDEX)) {
            assertNotNull(in, "색인이 없다(비어 있어도 생성기가 쓴다): " + ShimGenerator.FIELD_REDIRECTS_INDEX);
            long idx = new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank()).count();
            if (idx != lines) problems.add("색인 줄 " + idx + " != 리다이렉트 줄 " + lines);
        }
        assertEquals(List.of(), problems);
    }

    /**
     * 호환 계층 자신의 바이트코드가 리다이렉트 거울을 바로 읽고 쓰지 않는다(설계 4.2-5, 검토 9 — 거울은 늘 기본값). 껍데기 jar 쪽은 generateFullShells 가
     * 같은 검사({@link RedirectFieldChecks})로 멈춘다.
     */
    @Test
    void compatCodeNeverTouchesRedirectMirrors() throws Exception {
        ClassLoader cl = ShimSpecBuildTest.class.getClassLoader();
        List<RedirectFieldChecks.Redirect> redirects = RedirectFieldChecks.read(cl);
        java.net.URL here = cl.getResource("org/domi/furnace/compat/nms/NmsReflect.class");
        assertNotNull(here);
        Path root = Path.of(here.toURI()).getParent().getParent().getParent().getParent().getParent().getParent();
        Map<String, byte[]> classes = new HashMap<>();
        try (var files = Files.walk(root)) {
            for (Path p : files.filter(x -> x.toString().endsWith(".class")).toList()) {
                String n = root.relativize(p).toString().replace('\\', '/');
                classes.put(n.substring(0, n.length() - 6), Files.readAllBytes(p));
            }
        }
        assertFalse(classes.isEmpty());
        assertEquals(List.of(), RedirectFieldChecks.check(classes, n -> {
            byte[] b = classes.get(n);
            if (b == null) {
                try (InputStream in = cl.getResourceAsStream(n + ".class")) {
                    if (in == null) return null;
                    b = in.readAllBytes();
                } catch (IOException e) {
                    return null;
                }
            }
            return new ClassReader(b).getSuperName();
        }, redirects));
    }

    /**
     * 리다이렉트 줄의 접근자(FieldRedirects): 공개 정적 읽기(쓰기) 메서드가 있고, 몸통에 리플렉션·invokedynamic 이 없고, 첫 호출(null 검사의 예외 생성 빼고)이
     * read=owner 읽기면 소유 규칙 read, write(port 아님) 쓰기면 write, 아니면 대상이다. 색인 줄도 있어야 한다. 문제 글, 맞으면 null.
     */
    static String redirectAccessorProblem(String n, ShimLock.Member f, ShimSpec.Cls sc, ShimSpec.Member sm) throws IOException {
        String idx;
        try (InputStream in = ShimSpecBuildTest.class.getClassLoader().getResourceAsStream(ShimGenerator.FIELD_REDIRECTS_INDEX)) {
            idx = in == null ? "" : new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        return redirectAccessorProblem(read(ShimGenerator.FIELD_REDIRECTS), idx, n, f, sc, sm);
    }

    /** 위와 같고 컴파일 결과·색인 글을 받는다(생성기 시험이 합성 명세로 돌린다). */
    static String redirectAccessorProblem(Compiled acc, String idx, String n, ShimLock.Member f, ShimSpec.Cls sc, ShimSpec.Member sm) {
        String stem = ShimGenerator.redirectStem(n, f.name());
        boolean server = ShimSpec.isServerField(sm.target());   // => server(=별칭): 몸통이 NmsEntityFields.named/setNamed 를 부른다
        // 블록 엔티티(2026-12-06)는 NmsBlockEntityFields(port 만 — 쓰기 첫 호출도 setNamed)
        boolean blockEntity = server && n.startsWith("net/minecraft/world/level/block/entity/");
        // => bound(2026-12-16)·goal·goal-own(2026-12-22): 몸통이 NmsBoundFields.named/setNamed 를 부른다(port 만)
        boolean boundField = ShimSpec.isOwnValueField(sm.target());
        server |= boundField;
        String target = boundField ? "org/domi/furnace/compat/nms/NmsBoundFields" : server ? (blockEntity ? "org/domi/furnace/compat/nms/NmsBlockEntityFields" : "org/domi/furnace/compat/nms/NmsEntityFields")
                : sm.target().substring(0, sm.target().lastIndexOf('.')).replace('.', '/');
        String tName = server ? "named" : sm.target().substring(sm.target().lastIndexOf('.') + 1);
        List<String> out = new ArrayList<>();
        // 공개가 아닌 선언 클래스(색인 열한째 칸 object-self)면 접근자의 self 는 Object
        boolean objectSelf = idx.lines().anyMatch(l -> l.startsWith(n + "\t" + f.name() + "\t" + f.desc() + "\t") && l.endsWith("\t" + ShimGenerator.OBJECT_SELF));
        String selfT = objectSelf ? "java/lang/Object" : n;
        // 공개가 아닌 값 형(같은 칸 object-value)이면 주고받는 값은 Object
        boolean objectValue = idx.lines().anyMatch(l -> l.startsWith(n + "\t" + f.name() + "\t" + f.desc() + "\t") && l.endsWith("\t" + ShimGenerator.OBJECT_VALUE));
        String valueT = objectValue ? "Ljava/lang/Object;" : f.desc();
        String gk = "M get$" + stem + " (L" + selfT + ";)" + valueT;
        String sk = "M set$" + stem + " (L" + selfT + ";" + valueT + ")V";
        String owner = sc.owner() == null ? null : sc.owner().replace('.', '/');
        boolean port = sm.kind() == ShimSpec.Kind.PORT;
        checkAccessor(acc, gk, sm.kind() == ShimSpec.Kind.READ_OWNER ? owner + ".read" : resolvedTarget(target, tName), out);
        if (sm.write()) checkAccessor(acc, sk, port ? resolvedTarget(target, server ? "setNamed" : tName) : owner + ".write", out);
        else if (acc.members().containsKey(sk)) out.add("읽기 전용인데 쓰기 접근자가 있다 " + sk);
        if (idx.lines().noneMatch(l -> l.startsWith(n + "\t" + f.name() + "\t" + f.desc() + "\t"))) out.add("색인 줄이 없다");
        return out.isEmpty() ? null : n + "#" + f.name() + " 접근자: " + out;
    }

    private static String resolvedTarget(String cls, String name) { return cls + "." + name; }

    /** 명세가 c 의 (name, desc) 필드를 리다이렉트하나. */
    static boolean redirectsField(ShimSpec spec, String c, String name, String desc) {
        ShimSpec.Cls sc = spec.classes.get(c.replace('/', '.'));
        return sc != null && sc.members().stream().anyMatch(m -> m.body() == ShimSpec.Body.REDIRECT && m.name().equals(name)
                && (m.desc() == null || m.desc().equals(desc)));
    }

    /** 잠금의 상위 사슬로 c 가 sup 의 하위인가(잠금 밖 상위에서 멈춘다). */
    static boolean subclassInLock(ShimLock lock, String c, String sup) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String x = c; x != null && seen.add(x); ) {
            if (x.equals(sup)) return true;
            ShimLock.Cls k = lock.classes.get(x);
            x = k == null ? null : k.superName();
        }
        return false;
    }

    private static void checkAccessor(Compiled acc, String key, String first, List<String> out) {
        Integer a = acc.members().get(key);
        if (a == null) { out.add("없다 " + key); return; }
        if ((a & (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC)) != (Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC)) out.add("공개 정적이 아니다 " + key);
        if (!acc.badInsns().get(key).isEmpty()) out.add("리플렉션·invokedynamic " + key + " " + acc.badInsns().get(key));
        // 원시형 상자 씌우기(Integer.valueOf 등)는 호출로 치지 않는다
        List<String> calls = acc.firstCalls().get(key).stream().filter(c -> !c.equals("java/lang/NullPointerException.<init>")
                && !(c.startsWith("java/lang/") && c.endsWith(".valueOf"))).toList();
        if (calls.isEmpty() || !calls.get(0).equals(first)) out.add(key + " 의 첫 호출이 " + first + " 가 아니다: " + calls);
    }

    static Compiled read(String internalName, byte[] bytes) {
        {
            ClassReader r = new ClassReader(bytes);
            int[] inner = {-1};
            Map<String, Integer> members = new HashMap<>();
            Map<String, List<String>> calls = new HashMap<>();
            Map<String, List<String>> bad = new HashMap<>();
            r.accept(new ClassVisitor(Opcodes.ASM9) {
                @Override
                public void visitInnerClass(String name, String outer, String innerName, int access) {
                    if (name.equals(internalName)) inner[0] = access;
                }

                @Override
                public org.objectweb.asm.FieldVisitor visitField(int access, String name, String desc, String sig, Object value) {
                    members.put("F " + name + " " + desc, access);
                    return null;
                }

                @Override
                public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                    String key = "M " + name + " " + desc;
                    members.put(key, access);
                    List<String> c = new ArrayList<>();
                    List<String> b = new ArrayList<>();
                    calls.put(key, c);
                    bad.put(key, b);
                    return new MethodVisitor(Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int op, String owner, String n, String d, boolean itf) {
                            c.add(owner + "." + n);
                            if (owner.startsWith("java/lang/reflect/") || owner.equals("java/lang/invoke/MethodHandles") || owner.equals("java/lang/Class") && n.equals("forName")) b.add(owner + "." + n);
                        }

                        @Override
                        public void visitInvokeDynamicInsn(String n, String d, Handle bsm, Object... a) { b.add("invokedynamic " + n); }
                    };
                }
            }, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
            return new Compiled(r.getAccess(), inner[0], r.getSuperName(), List.of(r.getInterfaces()), signature(r), members, calls, bad);
        }
    }

    private static String signature(ClassReader r) {
        String[] s = {null};
        r.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int v, int a, String n, String sig, String sup, String[] itf) { s[0] = sig; }
        }, ClassReader.SKIP_CODE);
        return s[0];
    }

    static ShimLock lock() throws IOException {
        Properties mc = new Properties();
        try (var r = Files.newBufferedReader(Path.of("../gradle/minecraft.properties"), StandardCharsets.UTF_8)) {
            mc.load(r);
        }
        ShimLock l = ShimLock.read(Path.of("src/shimspec/shim-" + mc.getProperty("mc.version") + ".lock"));
        assertNotNull(l, "잠금 파일이 없다");
        return l;
    }

    static List<String> generatedIndex() throws IOException {
        try (InputStream in = ShimSpecBuildTest.class.getClassLoader().getResourceAsStream(ShimGenerator.GENERATED_INDEX)) {
            assertNotNull(in, "생성기 색인이 없다: " + ShimGenerator.GENERATED_INDEX);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().filter(l -> !l.isBlank()).toList();
        }
    }

    @Test
    void generatedClassesMatchTheLockedDeclarations() throws IOException {
        ShimLock lock = lock();
        ShimSpec spec = ShimSpec.readDir(Path.of("src/shimspec"));
        List<String> idx = generatedIndex();
        assertFalse(idx.isEmpty(), "시범 이전 패키지가 있으니 색인이 비면 안 된다");
        List<String> problems = new ArrayList<>();
        for (String line : idx) {
            String n = line.substring(2);
            ShimLock.Cls want = lock.classes.get(n);
            if (want == null) { problems.add(n + ": 색인에 있으나 잠금 파일에 없다"); continue; }
            Compiled got = read(n);
            if ((got.access() & CLASS_MASK) != (want.access() & CLASS_MASK)) problems.add(n + ": 클래스 접근 " + got.access() + " != " + want.access());
            if (want.innerAccess() >= 0 && (got.innerAccess() & INNER_MASK) != (want.innerAccess() & INNER_MASK)) problems.add(n + ": 안쪽 접근 " + got.innerAccess() + " != " + want.innerAccess());
            if (!java.util.Objects.equals(got.superName(), want.superName())) problems.add(n + ": 상위 " + got.superName() + " != " + want.superName());
            // 조각 머리가 더한 Furnace 전용 인터페이스(org/domi/furnace/…, 예: NmsPacket)와 Paper(Moonrise) 전용 인터페이스(ca/spottedleaf/…, 예: ChunkSystemLevel — 바닐라 잠금에 없다)는 잠금에 없는 것이 맞다 — 견줄 때 뺀다(서명에서는 인터페이스 자리만 지운다: 제네릭 Furnace 인터페이스도, 형식 인자 자리는 건드리지 않는다)
            List<String> gotIfaces = got.interfaces().stream().filter(i -> !i.startsWith("org/domi/furnace/") && !i.startsWith("ca/spottedleaf/")).toList();
            if (!gotIfaces.equals(want.interfaces())) problems.add(n + ": 인터페이스 " + got.interfaces() + " != " + want.interfaces());
            String gotSig = got.signature() == null ? null : JavaTypes.dropInterfaces(got.signature(), i -> i.startsWith("org/domi/furnace/") || i.startsWith("ca/spottedleaf/"));
            if (!java.util.Objects.equals(gotSig, want.signature())) problems.add(n + ": 제네릭 서명 " + got.signature() + " != " + want.signature());
            ShimSpec.Cls sc = spec.classes.get(n.replace('/', '.'));
            for (ShimLock.Member m : lock.members(n)) {
                String key = m.kind() + " " + m.name() + " " + m.desc();
                Integer acc = got.members().get(key);
                ShimSpec.Member sm = sc == null ? null : sc.members().stream().filter(x -> x.name().equals(m.name()) && (m.kind() == 'F' || !x.fieldOnly()) && (x.desc() == null
                        || (m.kind() == 'F' ? x.fieldDesc() && x.desc().equals(m.desc()) : !x.fieldDesc() && m.desc().startsWith(x.desc())))).findFirst().orElse(null);
                if (sm != null && sm.body() == ShimSpec.Body.REDIRECT) continue;   // redirectAccessorsMatchTheSpec 가 본다
                if (acc == null) { problems.add(n + ": 명세 멤버가 없다 " + key); continue; }
                if ((acc & MEMBER_MASK) != (m.access() & MEMBER_MASK)) problems.add(n + ": 멤버 접근 " + key + " " + acc + " != " + m.access());
                if (sm == null || m.kind() != 'M') continue;
                boolean generatedBody = sm.body() == ShimSpec.Body.DELEGATE || sm.body() == ShimSpec.Body.SELF || sm.body() == ShimSpec.Body.EMPTY;
                // read=owner·write 는 생성 몸통이든 손 몸통(@hand·@fast)이든 첫 호출이 소유 검사여야 한다
                if (generatedBody && !got.badInsns().get(key).isEmpty()) problems.add(n + ": 생성 몸통에 리플렉션·invokedynamic " + key + " " + got.badInsns().get(key));
                String own = ownerCheckProblem(got, n, key, sc, sm);
                if (own != null) problems.add(own);
            }
        }
        assertEquals(List.of(), problems);
    }
}
