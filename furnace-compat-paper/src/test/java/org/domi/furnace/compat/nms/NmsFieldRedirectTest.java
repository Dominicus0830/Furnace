package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 필드 리다이렉트 연결(설계 shell-refs-and-field-redirect-2026-11-27 4.3·4.8, PR C): 플러그인 바이트코드의 GETFIELD·PUTFIELD 가 접근자 정적 호출로 바뀌는지.
 * 대역 shim(net.minecraft.zz.Mob — 리다이렉트 필드를 선언하지 않는다)·접근자(zzgen.Probe)·색인을 임시 폴더에 두고 그 로더로 NmsSymbols 를 만든다.
 * 플러그인은 필드가 있는 컴파일용 스텁에 대고 컴파일한다(Paper 에 대고 컴파일한 jar 와 같은 모양).
 */
class NmsFieldRedirectTest {

    @TempDir
    static Path tmp;

    static URLClassLoader shim;
    static NmsSymbols symbols;
    static Path jar;
    static Map<String, byte[]> classes;
    /** jar 밖(libraries·다른 플러그인)에 있는 클래스 파일 — 서버가 변환기에 주는 읽기 길의 대역. */
    static Map<String, byte[]> outside = new HashMap<>();

    /** 실행 때 shim: 리다이렉트 필드가 없다(바닐라 필드 other 만). */
    static final Map<String, String> SHIM = Map.of(
            "net.minecraft.zz.Mob", """
                    package net.minecraft.zz;
                    @org.domi.furnace.compat.nms.NmsInheritable
                    public class Mob {
                        public int other = 1;
                        public Mob() {}
                    }
                    """,
            "net.minecraft.zz.Zombie", """
                    package net.minecraft.zz;
                    public class Zombie extends Mob {
                        public Zombie() {}
                    }
                    """,
            "zzgen.Probe", """
                    package zzgen;
                    public final class Probe {
                        public static final java.util.List<String> calls = new java.util.ArrayList<>();
                        public static int hurt = 5;
                        public static int get$Mob$hurtTime(net.minecraft.zz.Mob self) { calls.add("get " + self.getClass().getSimpleName()); return hurt; }
                        public static void set$Mob$hurtTime(net.minecraft.zz.Mob self, int v) { calls.add("set " + v); hurt = v; }
                        public static boolean get$Mob$hurtMarked(net.minecraft.zz.Mob self) { calls.add("marked"); return true; }
                        public static int get$Mob$secret(net.minecraft.zz.Mob self) { calls.add("secret"); return 9; }
                        public static int get$Mob$hidden(net.minecraft.zz.Mob self) { calls.add("hidden"); return 8; }
                    }
                    """);

    static final String INDEX = String.join("\n",
            "net/minecraft/zz/Mob\thurtTime\tI\t1\tzzgen/Probe\tget$Mob$hurtTime\tset$Mob$hurtTime\tread=owner\twrite",
            "net/minecraft/zz/Mob\thurtMarked\tZ\t1\tzzgen/Probe\tget$Mob$hurtMarked\t-\tread=any\t-",
            "net/minecraft/zz/Mob\tsecret\tI\t4\tzzgen/Probe\tget$Mob$secret\t-\tread=any\t-",
            "net/minecraft/zz/Mob\thidden\tI\t2\tzzgen/Probe\tget$Mob$hidden\t-\tread=any\t-",
            "");

    /** 컴파일용 스텁(jar 에 넣지 않는다): Paper 의 필드 모양. secret·hidden 은 컴파일되게 public 으로 두고 색인의 플래그(protected·private)로 판정한다. */
    static final Map<String, String> STUBS = Map.of(
            "net.minecraft.zz.Mob", """
                    package net.minecraft.zz;
                    public class Mob {
                        public int hurtTime;
                        public boolean hurtMarked;
                        public int secret;
                        public int hidden;
                        public int other;
                        public Mob() {}
                    }
                    """,
            "net.minecraft.zz.Zombie", "package net.minecraft.zz;\npublic class Zombie extends Mob { public Zombie() {} }\n",
            "other.Base", "package other;\npublic class Base { public int hurtTime; }\n");

    static final Map<String, String> PLUGIN = Map.of(
            "fr.ReflectOnly", """
                    package fr;
                    public class ReflectOnly {
                        public static Object field(Class<?> c, String n) throws Exception {
                            java.lang.reflect.Field f = c.getDeclaredField(n);
                            f.setAccessible(true);
                            return f;
                        }
                    }
                    """,
            "fr.ReflectRead", """
                    package fr;
                    public class ReflectRead {
                        public static int read(java.lang.reflect.Field f, Object o) throws Exception { return f.getInt(o); }
                    }
                    """,
            "fr.Use", """
                    package fr;
                    import net.minecraft.zz.Mob;
                    import net.minecraft.zz.Zombie;
                    public class Use {
                        public static int read(Zombie z) { return z.hurtTime; }
                        public static void write(Mob m, int v) { m.hurtTime = v; }
                        public static boolean marked(Mob m) { return m.hurtMarked; }
                        public static void mark(Mob m) { m.hurtMarked = true; }
                        public static int secret(Mob m) { return m.secret; }
                        public static int hidden(Mob m) { return m.hidden; }
                        public static int other(Mob m) { return m.other; }
                        public static int viaLambda(Mob m) { java.util.function.ToIntFunction<Mob> f = x -> x.hurtTime; return f.applyAsInt(m); }
                    }
                    """,
            "fr.MyMob", """
                    package fr;
                    public class MyMob extends net.minecraft.zz.Mob {
                        public void hit() { this.hurtTime = 10; }
                        public int seen() { return hurtTime; }
                        public int secretOf() { return this.secret; }
                    }
                    """,
            "fr.Hitter", """
                    package fr;
                    public class Hitter {
                        public static void hit(MyMob m) { m.hurtTime = 11; }
                    }
                    """,
            "fr.OwnField", """
                    package fr;
                    public class OwnField {
                        public int hurtTime = 3;
                        public static int get(OwnField o) { return o.hurtTime; }
                        public static int put(OwnField o) { o.hurtTime = 4; return o.hurtTime; }
                    }
                    """,
            "fr.Ext", """
                    package fr;
                    public class Ext extends other.Base {
                        public int read() { return this.hurtTime; }
                    }
                    """);

    @BeforeAll
    static void build() throws Exception {
        Path shimDir = Files.createDirectories(tmp.resolve("shim"));
        Path srcDir = Files.createDirectories(tmp.resolve("shim-src"));
        List<String> files = new ArrayList<>();
        for (Map.Entry<String, String> e : SHIM.entrySet()) {
            Path p = srcDir.resolve(e.getKey().replace('.', '/') + ".java");
            Files.createDirectories(p.getParent());
            Files.writeString(p, e.getValue(), StandardCharsets.UTF_8);
            files.add(p.toString());
        }
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        List<String> args = new ArrayList<>(List.of("-d", shimDir.toString(), "-cp", System.getProperty("java.class.path"), "-encoding", "UTF-8"));
        args.addAll(files);
        java.io.ByteArrayOutputStream err = new java.io.ByteArrayOutputStream();
        assertEquals(0, javac.run(null, null, err, args.toArray(String[]::new)), () -> err.toString());
        Path idx = shimDir.resolve(NmsSymbols.FIELD_REDIRECTS_INDEX);
        Files.createDirectories(idx.getParent());
        Files.writeString(idx, INDEX, StandardCharsets.UTF_8);
        shim = new URLClassLoader(new URL[] {shimDir.toUri().toURL()}, NmsFieldRedirectTest.class.getClassLoader());
        symbols = new NmsSymbols(shim);

        Map<String, String> src = new HashMap<>(STUBS);
        src.putAll(PLUGIN);
        Path compiled = JarCompiler.jar(tmp.resolve("compiled.jar"), "name: Redirecty\nversion: '1'\nmain: fr.Use\n", src, Set.of("net.minecraft."));
        classes = NmsLinkerTest.read(compiled);
        outside.put("other/Base", classes.remove("other.Base"));   // 라이브러리 플러그인의 클래스: 이 jar 에는 없다
        classes.put("fr.Handles", handles());
        jar = tmp.resolve("redirecty.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            for (Map.Entry<String, byte[]> e : classes.entrySet()) {
                out.putNextEntry(new JarEntry(e.getKey().replace('.', '/') + ".class"));
                out.write(e.getValue());
                out.closeEntry();
            }
        }
    }

    /** javac 가 내지 않는 필드 핸들 상수·부트스트랩 인자 핸들(ASM 으로 만든다). */
    static byte[] handles() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "fr/Handles", null, "java/lang/Object", null);
        Handle mobGet = new Handle(Opcodes.H_GETFIELD, "net/minecraft/zz/Mob", "hurtTime", "I", false);
        Handle zombieGet = new Handle(Opcodes.H_GETFIELD, "net/minecraft/zz/Zombie", "hurtTime", "I", false);
        Handle mobPut = new Handle(Opcodes.H_PUTFIELD, "net/minecraft/zz/Mob", "hurtMarked", "Z", false);
        for (Object[] h : new Object[][] {{"mobGetter", mobGet}, {"zombieGetter", zombieGet}, {"markedSetter", mobPut}}) {
            MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, (String) h[0], "()Ljava/lang/invoke/MethodHandle;", null, null);
            mv.visitCode();
            mv.visitLdcInsn(h[1]);
            mv.visitInsn(Opcodes.ARETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
        }
        // 부트스트랩: 받은 핸들을 그대로 호출 자리로
        MethodVisitor bsm = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "bsm",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;)Ljava/lang/invoke/CallSite;", null, null);
        bsm.visitCode();
        bsm.visitTypeInsn(Opcodes.NEW, "java/lang/invoke/ConstantCallSite");
        bsm.visitInsn(Opcodes.DUP);
        bsm.visitVarInsn(Opcodes.ALOAD, 3);
        bsm.visitVarInsn(Opcodes.ALOAD, 2);
        bsm.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/invoke/MethodHandle", "asType", "(Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/MethodHandle;", false);
        bsm.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/invoke/ConstantCallSite", "<init>", "(Ljava/lang/invoke/MethodHandle;)V", false);
        bsm.visitInsn(Opcodes.ARETURN);
        bsm.visitMaxs(0, 0);
        bsm.visitEnd();
        Handle boot = new Handle(Opcodes.H_INVOKESTATIC, "fr/Handles", "bsm",
                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;)Ljava/lang/invoke/CallSite;", false);
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "indy", "(Lnet/minecraft/zz/Mob;)I", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInvokeDynamicInsn("get", "(Lnet/minecraft/zz/Mob;)I", boot, mobGet);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    static NmsClassTransformer transformer() {
        Set<String> own = new java.util.HashSet<>();
        for (String n : classes.keySet()) own.add(n.replace('.', '/'));
        return new NmsClassTransformer("Redirecty", own, NmsClassTransformer.Options.DEFAULT, symbols, jar);
    }

    /** 서버 PluginClassLoader 처럼(자식 우선, 변환) — 부모는 대역 shim 로더. */
    static final class Loader extends ClassLoader {
        private final NmsClassTransformer t;

        Loader(NmsClassTransformer t) {
            super(shim);
            this.t = t;
        }

        @Override
        protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
            synchronized (getClassLoadingLock(name)) {
                Class<?> c = findLoadedClass(name);
                if (c == null && classes.containsKey(name)) {
                    byte[] b = classes.get(name);
                    byte[] x = t.transform(outside::get, name.replace('.', '/'), b);
                    if (x != null) b = x;
                    c = defineClass(name, b, 0, b.length);
                }
                return c != null ? c : super.loadClass(name, resolve);
            }
        }
    }

    static Loader loader;

    @SuppressWarnings("unchecked")
    static List<String> calls() throws Exception { return (List<String>) shim.loadClass("zzgen.Probe").getField("calls").get(null); }

    static void hurt(int v) throws Exception { shim.loadClass("zzgen.Probe").getField("hurt").setInt(null, v); }

    static int hurt() throws Exception { return shim.loadClass("zzgen.Probe").getField("hurt").getInt(null); }

    static Object mob(String cls) throws Exception { return shim.loadClass("net.minecraft.zz." + cls).getConstructor().newInstance(); }

    static Object call(String cls, String name, Object... args) throws Throwable {
        Class<?> c = loader.loadClass(cls);
        for (Method m : c.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
                try {
                    return m.invoke(null, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            }
        }
        throw new AssertionError("no method " + name);
    }

    static Object callOn(Object self, String name) throws Throwable {
        try {
            return self.getClass().getMethod(name).invoke(self);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }

    @BeforeEach
    void fresh() throws Exception {
        loader = new Loader(transformer());
        calls().clear();
        hurt(5);
        NmsFieldLinks.reset();
    }

    @Test
    void getAndPutGoThroughTheAccessorForTheDeclaringClassAndSubclassOwners() throws Throwable {
        assertEquals(5, call("fr.Use", "read", mob("Zombie")), "GETFIELD Zombie.hurtTime — 하위 소유도 선언(Mob)까지 풀린다");
        call("fr.Use", "write", mob("Mob"), 7);
        assertEquals(7, hurt());
        assertEquals(true, call("fr.Use", "marked", mob("Mob")));
        assertEquals(7, call("fr.Use", "viaLambda", mob("Zombie")), "람다 몸통(합성 메서드)도 바뀐다");
        assertEquals(List.of("get Zombie", "set 7", "marked", "get Zombie"), calls());
        assertEquals(1, call("fr.Use", "other", mob("Mob")), "리다이렉트가 아닌 필드는 그대로");
        Map<String, Long> linked = NmsFieldLinks.snapshot();
        assertEquals(3L, linked.get("Redirecty\tnet.minecraft.zz.Mob#hurtTime : int"), "이은 자리: read·write·람다");
        assertEquals(1L, linked.get("Redirecty\tnet.minecraft.zz.Mob#hurtMarked : boolean"));
    }

    @Test
    void readOnlyWritesAndUnreachableFieldsTrapLikeTheJvm() throws Throwable {
        Throwable t = assertThrows(Throwable.class, () -> call("fr.Use", "mark", mob("Mob")));
        assertInstanceOf(UnsupportedNmsLink.Field.class, t, t::toString);
        assertTrue(t.getMessage().contains("read-only") || t.getMessage().contains("읽기 전용"), t.getMessage());
        Throwable p = assertThrows(Throwable.class, () -> call("fr.Use", "secret", mob("Mob")));
        assertInstanceOf(UnsupportedNmsLink.Access.class, p, "protected 필드를 하위 클래스가 아닌 곳에서: " + p);
        assertInstanceOf(IllegalAccessError.class, p);
        Throwable h = assertThrows(Throwable.class, () -> call("fr.Use", "hidden", mob("Mob")));
        assertInstanceOf(UnsupportedNmsLink.Access.class, h, "private 필드: " + h);
        assertEquals(List.of(), calls(), "덫은 접근자에 닿지 않는다");
    }

    @Test
    void pluginSubclassFieldsResolveThroughTheJarHeads() throws Throwable {
        Object my = loader.loadClass("fr.MyMob").getConstructor().newInstance();
        callOn(my, "hit");
        assertEquals(10, hurt(), "this.hurtTime = 10 (PUTFIELD MyMob.hurtTime) — jar 머리로 상위 Mob 까지 풀린다");
        assertEquals(10, callOn(my, "seen"));
        assertEquals(9, callOn(my, "secretOf"), "protected 는 하위 클래스에서 자기 형식으로 닿는다");
        call("fr.Hitter", "hit", my);
        assertEquals(11, hurt(), "NMS 이름이 없는 클래스도(리다이렉트 이름 첫 거름) 바뀐다");
    }

    @Test
    void reflectionHooksOpenOnlyClassesThatReadOrWriteFields() {
        // 걸개는 문턱 없이 달되(설계 4.4 검토 4), Field 이름만 있고 읽기·쓰기 호출이 없는 클래스는 열지 않는다(기동 시간 — 실제 플러그인 100개에서 2만여 클래스)
        assertFalse(NmsClassTransformer.callsReflectAccess(classes.get("fr.ReflectOnly")));
        assertTrue(NmsClassTransformer.callsReflectAccess(classes.get("fr.ReflectRead")));
        assertNull(transformer().transform("fr/ReflectOnly", classes.get("fr.ReflectOnly")));
        assertNotNull(transformer().transform("fr/ReflectRead", classes.get("fr.ReflectRead")), "Field.getInt 에는 걸개");
    }

    @Test
    void fieldsThePluginDeclaresItselfAreUntouched() throws Throwable {
        Object o = loader.loadClass("fr.OwnField").getConstructor().newInstance();
        assertEquals(3, call("fr.OwnField", "get", o));
        assertEquals(4, call("fr.OwnField", "put", o));
        assertEquals(List.of(), calls());
        byte[] out = transformer().transform("fr/OwnField", classes.get("fr.OwnField"));
        assertTrue(out == null || fieldInsns(out).contains("GETFIELD fr/OwnField.hurtTime"), "바꾸지 않는다");
    }

    @Test
    void ownersWhoseChainLeavesTheJarFollowThePluginsClassFiles() {
        // other.Base 는 이 jar 에도 서버에도 없지만 플러그인이 보는 곳(libraries·의존 플러그인)에 있다 — Paper 처럼 그 클래스의 필드로 둔다
        byte[] seen = transformer().transform(outside::get, "fr/Ext", classes.get("fr.Ext"));
        assertTrue(seen == null || fieldInsns(seen).contains("GETFIELD fr/Ext.hurtTime"), "라이브러리가 선언한 필드는 그대로");
        // 어디에도 없으면(Paper 에서도 NoClassDefFoundError) 풀 수 없으니 덫
        byte[] out = transformer().transform(n -> null, "fr/Ext", classes.get("fr.Ext"));
        assertNotNull(out);
        List<String> insns = fieldInsns(out);
        assertFalse(insns.contains("GETFIELD fr/Ext.hurtTime"), insns.toString());
        assertTrue(insns.contains("CALL org/domi/furnace/compat/nms/NmsTrap.call"), insns.toString());
    }

    @Test
    void handleConstantsAndBootstrapArgumentsAreLinked() throws Throwable {
        java.lang.invoke.MethodHandle mh = (java.lang.invoke.MethodHandle) call("fr.Handles", "mobGetter");
        assertEquals(5, (int) mh.invoke(mob("Zombie")), "H_GETFIELD Mob.hurtTime → 접근자 H_INVOKESTATIC (형식 (Mob)int 그대로)");
        Throwable z = assertThrows(Throwable.class, () -> call("fr.Handles", "zombieGetter"));
        assertInstanceOf(UnsupportedNmsLink.Field.class, z, "하위 소유 필드 핸들은 형식이 달라 덫: " + z);
        Throwable w = assertThrows(Throwable.class, () -> call("fr.Handles", "markedSetter"));
        assertInstanceOf(UnsupportedNmsLink.Field.class, w, "읽기 전용 필드의 H_PUTFIELD: " + w);
        hurt(6);
        assertEquals(6, call("fr.Handles", "indy", mob("Mob")), "부트스트랩 인자의 필드 핸들");
    }

    @Test
    void reportCountsRedirectedFieldsAsPresent() {
        assertTrue(symbols.redirectsField("net/minecraft/zz/Zombie", "hurtTime", "I", true));
        assertTrue(symbols.redirectsField("net/minecraft/zz/Mob", "hurtMarked", "Z", false));
        assertFalse(symbols.redirectsField("net/minecraft/zz/Mob", "hurtMarked", "Z", true), "읽기 전용 쓰기는 없음으로 센다");
        assertFalse(symbols.redirectsField("net/minecraft/zz/Mob", "other", "I", false));
        assertFalse(symbols.hasField("net/minecraft/zz/Mob", "hurtTime", "I"), "shim 에는 필드가 없다(거울은 PR D)");
    }

    @Test
    void withoutTheJarAPluginSubclassOwnerIsUnresolvable() {
        Set<String> own = new java.util.HashSet<>();
        for (String n : classes.keySet()) own.add(n.replace('.', '/'));
        NmsClassTransformer noJar = new NmsClassTransformer("Redirecty", own, NmsClassTransformer.Options.DEFAULT, symbols);
        List<String> insns = fieldInsns(noJar.transform("fr/Hitter", classes.get("fr.Hitter")));
        assertTrue(insns.contains("CALL org/domi/furnace/compat/nms/NmsTrap.call"), "jar 머리를 모르면 조용히 두지 않고 덫: " + insns);
        assertNull(symbols.resolveField("fr/Nope", "hurtTime", "I", c -> null).redirect());
    }

    /** 바뀐 클래스의 필드 명령·정적 호출 요약("GETFIELD 소유.이름", "CALL 소유.이름"). */
    static List<String> fieldInsns(byte[] bytes) {
        List<String> out = new ArrayList<>();
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitFieldInsn(int opcode, String owner, String n, String d) {
                        out.add((opcode == Opcodes.GETFIELD ? "GETFIELD " : opcode == Opcodes.PUTFIELD ? "PUTFIELD " : "STATIC ") + owner + "." + n);
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String n, String d, boolean itf) {
                        if (opcode == Opcodes.INVOKESTATIC) out.add("CALL " + owner + "." + n);
                    }
                };
            }
        }, 0);
        return out;
    }
}
