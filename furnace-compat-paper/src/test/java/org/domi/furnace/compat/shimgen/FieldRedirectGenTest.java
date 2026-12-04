package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 필드 리다이렉트 명세(=&gt;, 설계 shell-refs-and-field-redirect-2026-11-27 4.1·4.2) 시험: 문법·검사 오류, 생성 접근자(소유 검사 → 대상, port 는 검사 없음,
 * 읽기 전용은 쓰기 접근자 없음, null 이면 JVM 처럼 NullPointerException), 색인 줄, shim 의 거울 필드(PR D — 같은 모양, final 은 상수 아님), 넓은 형식 거절.
 */
class FieldRedirectGenTest {

    @TempDir
    Path tmp;

    static final String SPEC = """
            import org.domi.furnace.compat.shimgen.ShimGenFixtures
            class net.minecraft.zz.Thing  owner=org.domi.furnace.compat.shimgen.ShimGenFixtures$Owner
              <init> -> @empty
              hurt   => ShimGenFixtures.hurt read=owner write
              marked => ShimGenFixtures.marked port write
              seen   => ShimGenFixtures.seen read=any
            """;

    static final String LOCK = String.join("\n",
            "#furnace-shim-lock\t1\ttest",
            "C\tnet/minecraft/zz/Thing\t33\tjava/lang/Object\t-\t-\t-\tt",
            "F\tnet/minecraft/zz/Thing\thurt\tI\t1\t-",
            "F\tnet/minecraft/zz/Thing\tmarked\tZ\t1\t-",
            "F\tnet/minecraft/zz/Thing\tseen\tI\t17\t-",
            "M\tnet/minecraft/zz/Thing\t<init>\t()V\t1\t-",
            "");

    @BeforeEach
    void reset() {
        ShimGenFixtures.calls.clear();
        ShimGenFixtures.owner = null;
        ShimGenFixtures.hurt = 0;
        ShimGenFixtures.x = 1.5;
    }

    record Built(ShimGenerator.Result result, URLClassLoader loader, Path classes) {}

    Built build(String specText, String lockText) throws Exception {
        ShimSpec spec = new ShimSpec();
        spec.parse("t.spec", specText);
        ShimGenerator g = new ShimGenerator(spec, ShimLock.parse(lockText), Files.createDirectories(tmp.resolve("frag")),
                List.of(Files.createDirectories(tmp.resolve("hand"))), List.of());
        ShimGenerator.Result r = g.generate();
        Path src = Files.createDirectories(tmp.resolve("gen"));
        List<String> files = new ArrayList<>();
        for (Map.Entry<String, String> e : r.files().entrySet()) {
            Path p = src.resolve(e.getKey() + ".java");
            Files.createDirectories(p.getParent());
            Files.writeString(p, e.getValue(), StandardCharsets.UTF_8);
            files.add(p.toString());
        }
        Path out = Files.createDirectories(tmp.resolve("classes"));
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        List<String> args = new ArrayList<>(List.of("-d", out.toString(), "-cp", System.getProperty("java.class.path"), "-encoding", "UTF-8"));
        args.addAll(files);
        java.io.ByteArrayOutputStream err = new java.io.ByteArrayOutputStream();
        int rc = javac.run(null, null, err, args.toArray(String[]::new));
        assertEquals(0, rc, () -> "생성 소스가 컴파일되지 않는다:\n" + err + "\n" + r.files());
        // 자식 먼저: 실제 명세에도 리다이렉트 줄이 생겨 시험 클래스 경로에 진짜 FieldRedirects 가 있다 — 이 명세로 만든 클래스가 이겨야 한다
        return new Built(r, new URLClassLoader(new URL[] {out.toUri().toURL()}, getClass().getClassLoader()) {
            @Override
            protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                synchronized (getClassLoadingLock(name)) {
                    Class<?> c = findLoadedClass(name);
                    if (c == null && Files.exists(out.resolve(name.replace('.', '/') + ".class"))) c = findClass(name);
                    if (c == null) return super.loadClass(name, resolve);
                    if (resolve) resolveClass(c);
                    return c;
                }
            }
        }, out);
    }

    static Object call(Method m, Object... args) throws Throwable {
        try {
            return m.invoke(null, args);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @Test
    void accessorsCheckOwnershipFirstThenCallTheTarget() throws Throwable {
        Built b = build(SPEC, LOCK);
        Class<?> thing = b.loader().loadClass("net.minecraft.zz.Thing");
        Class<?> acc = b.loader().loadClass(ShimGenerator.FIELD_REDIRECTS.replace('/', '.'));
        Object t = thing.getConstructor().newInstance();
        // 거울 필드(PR D): Paper 와 같은 이름·형식·접근. final 이어도 상수가 아니다(초기화 블록에서 기본값)
        java.lang.reflect.Field mirror = thing.getDeclaredField("hurt");
        assertEquals(int.class, mirror.getType());
        assertEquals(java.lang.reflect.Modifier.PUBLIC, mirror.getModifiers());
        java.lang.reflect.Field seen = thing.getDeclaredField("seen");
        assertEquals(java.lang.reflect.Modifier.PUBLIC | java.lang.reflect.Modifier.FINAL, seen.getModifiers());
        assertEquals(0, seen.getInt(t));
        assertEquals(boolean.class, thing.getDeclaredField("marked").getType());
        assertNull(seenConstant(b), "final 거울에 ConstantValue 가 있으면 javac 가 읽기를 접는다");

        Method getHurt = acc.getMethod("get$Thing$hurt", thing);
        Method setHurt = acc.getMethod("set$Thing$hurt", thing, int.class);
        call(setHurt, t, 7);
        assertEquals(7, call(getHurt, t));
        assertEquals(List.of("write Thing#hurt", "setHurt 7", "read Thing#hurt", "hurt"), ShimGenFixtures.calls, "검사가 대상보다 먼저");

        ShimGenFixtures.calls.clear();
        assertEquals(true, call(acc.getMethod("get$Thing$marked", thing), t));
        call(acc.getMethod("set$Thing$marked", thing, boolean.class), t, false);
        assertEquals(List.of("marked", "setMarked false"), ShimGenFixtures.calls, "port 는 서버 쪽이 검사한다 — 접근자에 검사가 없다");

        ShimGenFixtures.calls.clear();
        assertEquals(3, call(acc.getMethod("get$Thing$seen", thing), t));
        assertEquals(List.of("seen"), ShimGenFixtures.calls);
        assertThrows(NoSuchMethodException.class, () -> acc.getMethod("set$Thing$seen", thing, int.class), "write 가 없으면 읽기 전용");

        // 다른 스레드가 주인이면 쓰기는 대상에 닿기 전에 던진다
        ShimGenFixtures.calls.clear();
        ShimGenFixtures.owner = new Thread(() -> {});
        Throwable e = assertThrows(IllegalStateException.class, () -> call(setHurt, t, 9));
        assertTrue(e.getMessage().contains("write Thing#hurt"), e.getMessage());
        assertEquals(7, ShimGenFixtures.hurt);
        ShimGenFixtures.owner = null;

        // JVM 의 GETFIELD/PUTFIELD 처럼 null 이면 NullPointerException(검사·대상보다 먼저)
        ShimGenFixtures.calls.clear();
        assertThrows(NullPointerException.class, () -> call(getHurt, (Object) null));
        assertThrows(NullPointerException.class, () -> call(setHurt, null, 1));
        assertEquals(List.of(), ShimGenFixtures.calls);

        assertEquals(List.of(
                "net/minecraft/zz/Thing\thurt\tI\t1\t" + ShimGenerator.FIELD_REDIRECTS + "\tget$Thing$hurt\tset$Thing$hurt\tread=owner\twrite",
                "net/minecraft/zz/Thing\tmarked\tZ\t1\t" + ShimGenerator.FIELD_REDIRECTS + "\tget$Thing$marked\tset$Thing$marked\tport\tport",
                "net/minecraft/zz/Thing\tseen\tI\t17\t" + ShimGenerator.FIELD_REDIRECTS + "\tget$Thing$seen\t-\tread=any\t-"), b.result().redirects());
    }

    @Test
    void buildTestAcceptsTheGeneratedAccessors() throws Exception {
        Built b = build(SPEC, LOCK);
        ShimSpec spec = new ShimSpec();
        spec.parse("t.spec", SPEC);
        ShimSpec.Cls sc = spec.classes.get("net.minecraft.zz.Thing");
        ShimLock lock = ShimLock.parse(LOCK);
        ShimSpecBuildTest.Compiled acc = ShimSpecBuildTest.read(ShimGenerator.FIELD_REDIRECTS,
                Files.readAllBytes(b.classes().resolve(ShimGenerator.FIELD_REDIRECTS + ".class")));
        String idx = String.join("\n", b.result().redirects());
        for (ShimLock.Member f : lock.members("net/minecraft/zz/Thing")) {
            if (f.kind() != 'F') continue;
            ShimSpec.Member sm = sc.members().stream().filter(x -> x.name().equals(f.name())).findFirst().orElseThrow();
            assertNull(ShimSpecBuildTest.redirectAccessorProblem(acc, idx, "net/minecraft/zz/Thing", f, sc, sm));
        }
        // 소유 검사가 빠진 접근자는 빌드 시험이 잡는다(read=owner 인데 첫 호출이 대상)
        ShimSpec.Member asOwner = new ShimSpec.Member("seen", null, ShimSpec.Body.REDIRECT, "org.domi.furnace.compat.shimgen.ShimGenFixtures.seen",
                ShimSpec.Kind.READ_OWNER, "t.spec", 9, false);
        String p = ShimSpecBuildTest.redirectAccessorProblem(acc, idx, "net/minecraft/zz/Thing", lock.members("net/minecraft/zz/Thing").get(2), sc, asOwner);
        assertTrue(p != null && p.contains("첫 호출"), String.valueOf(p));
    }

    static String specError(String spec) {
        ShimSpec s = new ShimSpec();
        return assertThrows(IllegalArgumentException.class, () -> s.parse("t.spec", spec)).getMessage();
    }

    @Test
    void grammarMistakesAreReportedWithFileAndLine() {
        String head = "import org.domi.furnace.compat.shimgen.ShimGenFixtures\nclass net.minecraft.zz.Thing\n";
        assertTrue(specError(head + "  hurt => ShimGenFixtures.hurt write\n").contains("t.spec:3: a redirect line needs a read check"));
        assertTrue(specError(head + "  hurt => ShimGenFixtures.hurt read=any read=owner\n").contains("only one read check"));
        assertTrue(specError(head + "  hurt => ShimGenFixtures.hurt write read=any\n").contains("read check before write"));
        assertTrue(specError(head + "  hurt => ShimGenFixtures.hurt read=any write write\n").contains("write appears twice"));
        assertTrue(specError(head + "  hurt => @hand read=any\n").contains("Class.method"));
        assertTrue(specError(head + "  hurt => Nope.hurt read=any\n").contains("name not imported"));
        assertTrue(specError(head + "  hurt() => ShimGenFixtures.hurt read=any\n").contains("field descriptor"));
        assertTrue(specError(head + "  hurt => ShimGenFixtures.hurt read=any sometimes\n").contains("unknown attribute: sometimes"));
        assertTrue(specError(head + "  getX -> ShimGenFixtures.x port\n").contains("port is for field redirect lines"));
        assertTrue(specError("import org.domi.furnace.compat.shimgen.ShimGenFixtures\nref net.minecraft.zz.Thing\n  hurt => ShimGenFixtures.hurt read=any\n")
                .contains("ref members are names only"));
    }

    String genError(String spec, String lock) throws Exception {
        ShimSpec s = new ShimSpec();
        s.parse("t.spec", spec);
        ShimGenerator g = new ShimGenerator(s, ShimLock.parse(lock), Files.createDirectories(tmp.resolve("frag")),
                List.of(Files.createDirectories(tmp.resolve("hand"))), List.of());
        return assertThrows(IllegalStateException.class, g::generate).getMessage();
    }

    /** 컴파일된 Thing 의 seen 필드 ConstantValue(없으면 null). */
    static Object seenConstant(Built b) throws java.io.IOException {
        Object[] v = {null};
        new org.objectweb.asm.ClassReader(Files.readAllBytes(b.classes().resolve("net/minecraft/zz/Thing.class"))).accept(new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
            @Override
            public org.objectweb.asm.FieldVisitor visitField(int access, String name, String descriptor, String signature, Object value) {
                if (name.equals("seen")) v[0] = value;
                return null;
            }
        }, 0);
        return v[0];
    }

    @Test
    void wideFieldTypesGetAccessorsToo() throws Throwable {
        // PR F: long·double·float 필드도 리다이렉트된다(리플렉션 setLong·setDouble 걸개는 NmsFieldReflectTest)
        String spec = SPEC + "  x      => ShimGenFixtures.x read=owner write\n";
        String lock = LOCK.replace("F\tnet/minecraft/zz/Thing\tseen", "F\tnet/minecraft/zz/Thing\tx\tD\t1\t-\nF\tnet/minecraft/zz/Thing\tseen");
        Built b = build(spec, lock);
        Class<?> thing = b.loader().loadClass("net.minecraft.zz.Thing");
        Class<?> acc = b.loader().loadClass(ShimGenerator.FIELD_REDIRECTS.replace('/', '.'));
        assertEquals(double.class, thing.getDeclaredField("x").getType());
        Object t = thing.getConstructor().newInstance();
        call(acc.getMethod("set$Thing$x", thing, double.class), t, 2.5);
        assertEquals(2.5, call(acc.getMethod("get$Thing$x", thing), t));
        assertEquals(List.of("write Thing#x", "x= 2.5", "read Thing#x", "x"), ShimGenFixtures.calls);
    }

    @Test
    void generatorRefusesWhatTheJvmWouldNotAllow() throws Exception {
        String noOwner = SPEC.replace("  owner=org.domi.furnace.compat.shimgen.ShimGenFixtures$Owner", "");
        String e = genError(noOwner, LOCK);
        assertTrue(e.contains("t.spec:4: read=owner needs owner="), e);
        assertTrue(!e.contains("t.spec:5"), "port write 는 owner= 가 없어도 된다(서버 쪽이 검사): " + e);
        assertTrue(!e.contains("t.spec:6"), "read=any 읽기 전용은 owner= 가 없어도 된다: " + e);
        assertTrue(genError(SPEC.replace("seen   => ShimGenFixtures.seen read=any", "seen   => ShimGenFixtures.seen read=any write"), LOCK)
                .contains("is final in vanilla - drop write"));
        assertTrue(genError(SPEC, LOCK.replace("hurt\tI\t1\t-", "hurt\tI\t9\t-")).contains("redirects instance fields only"));
        assertTrue(genError(SPEC, LOCK.replace("C\tnet/minecraft/zz/Thing\t33", "C\tnet/minecraft/zz/Thing\t32")).contains("not public"));
    }
}
