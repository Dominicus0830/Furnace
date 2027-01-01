package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 필드 리다이렉트 2단계(설계 shell-refs-and-field-redirect-2026-11-27 4.4·4.8, PR D): shim 의 거울 필드가 리플렉션에 Paper 와 같은 Field 를 주고,
 * 값은 늘 접근자로 오간다 — {@code Field.get*·set*}(NMS 이름이 없는 범용 도우미 클래스 포함), {@code findGetter·findSetter·unreflectGetter·unreflectSetter},
 * VarHandle 의 읽기·쓰기(견주고 바꾸기는 거절), 접근 검사는 원래 호출 그대로, 동시 쓰기가 사라지지 않음. 대역 shim(net.minecraft.zy)·접근자(zygen.Probe)·색인은 임시 폴더.
 */
class NmsFieldReflectTest {

    @TempDir
    static Path tmp;

    static URLClassLoader shim;
    static NmsSymbols symbols;
    static Map<String, byte[]> classes;

    /** 실행 때 shim: 리다이렉트 필드는 생성기처럼 거울로 선언한다(값은 접근자). guarded 는 Paper 에서 protected. */
    static final Map<String, String> SHIM = Map.of(
            "net.minecraft.zy.Mob", """
                    package net.minecraft.zy;
                    public class Mob {
                        public int hurtTime;
                        public boolean hurtMarked;
                        protected int guarded;
                        public int other = 1;
                        public int broken;
                        public long age;
                        public double speed;
                        public float scale;
                        public Mob() {}
                    }
                    """,
            "net.minecraft.zy.Zombie", "package net.minecraft.zy;\npublic class Zombie extends Mob { public Zombie() {} }\n",
            "zygen.Probe", """
                    package zygen;
                    public final class Probe {
                        public static final java.util.List<String> calls = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
                        public static volatile int hurt = 5;
                        public static int get$Mob$hurtTime(net.minecraft.zy.Mob self) { calls.add("get " + self.getClass().getSimpleName()); return hurt; }
                        public static void set$Mob$hurtTime(net.minecraft.zy.Mob self, int v) { calls.add("set " + v); hurt = v; }
                        public static boolean get$Mob$hurtMarked(net.minecraft.zy.Mob self) { calls.add("marked"); return true; }
                        public static int get$Mob$guarded(net.minecraft.zy.Mob self) { calls.add("guarded"); return 8; }
                        public static volatile long age = 40L;
                        public static volatile double speed = 0.25;
                        public static volatile float scale = 1.5F;
                        public static long get$Mob$age(net.minecraft.zy.Mob self) { return age; }
                        public static void set$Mob$age(net.minecraft.zy.Mob self, long v) { calls.add("age " + v); age = v; }
                        public static double get$Mob$speed(net.minecraft.zy.Mob self) { return speed; }
                        public static void set$Mob$speed(net.minecraft.zy.Mob self, double v) { calls.add("speed " + v); speed = v; }
                        public static float get$Mob$scale(net.minecraft.zy.Mob self) { return scale; }
                        public static void set$Mob$scale(net.minecraft.zy.Mob self, float v) { calls.add("scale " + v); scale = v; }
                    }
                    """);

    static final String INDEX = String.join("\n",
            "net/minecraft/zy/Mob\thurtTime\tI\t1\tzygen/Probe\tget$Mob$hurtTime\tset$Mob$hurtTime\tread=owner\twrite",
            "net/minecraft/zy/Mob\thurtMarked\tZ\t1\tzygen/Probe\tget$Mob$hurtMarked\t-\tread=any\t-",
            "net/minecraft/zy/Mob\tguarded\tI\t4\tzygen/Probe\tget$Mob$guarded\t-\tread=any\t-",
            "net/minecraft/zy/Mob\tbroken\tI\t1\tzygen/Probe\tget$Mob$nope\t-\tread=any\t-",
            "net/minecraft/zy/Mob\tage\tJ\t1\tzygen/Probe\tget$Mob$age\tset$Mob$age\tread=any\twrite",
            "net/minecraft/zy/Mob\tspeed\tD\t1\tzygen/Probe\tget$Mob$speed\tset$Mob$speed\tread=any\twrite",
            "net/minecraft/zy/Mob\tscale\tF\t1\tzygen/Probe\tget$Mob$scale\tset$Mob$scale\tread=any\twrite",
            "");

    static final Map<String, String> PLUGIN = Map.of(
            "fx.HandleUser", """
                    package fx;
                    /** 핸들을 만드는 쪽(Lookup)을 모르고 받아서 쓰기만 하는 클래스. */
                    public class HandleUser {
                        public static Object read(java.lang.invoke.VarHandle h, Object o) { return h.get(o); }
                    }
                    """,
            // NMS 이름 글자가 하나도 없는 범용 도우미(클래스·이름을 인자로 받는다) — 걸개가 문턱 없이 붙어야 한다(검토 4)
            "fx.Util", """
                    package fx;
                    import java.lang.invoke.MethodHandle;
                    import java.lang.invoke.MethodHandles;
                    import java.lang.reflect.Field;
                    public class Util {
                        public static int getInt(Field f, Object o) throws Exception { return f.getInt(o); }
                        public static Object get(Field f, Object o) throws Exception { return f.get(o); }
                        public static long getLong(Field f, Object o) throws Exception { return f.getLong(o); }
                        public static double getDouble(Field f, Object o) throws Exception { return f.getDouble(o); }
                        public static boolean getBoolean(Field f, Object o) throws Exception { return f.getBoolean(o); }
                        public static void setInt(Field f, Object o, int v) throws Exception { f.setInt(o, v); }
                        public static void setByte(Field f, Object o, byte v) throws Exception { f.setByte(o, v); }
                        public static void set(Field f, Object o, Object v) throws Exception { f.set(o, v); }
                        public static void setBoolean(Field f, Object o, boolean v) throws Exception { f.setBoolean(o, v); }
                        public static void setLong(Field f, Object o, long v) throws Exception { f.setLong(o, v); }
                        public static void setDouble(Field f, Object o, double v) throws Exception { f.setDouble(o, v); }
                        public static void setFloat(Field f, Object o, float v) throws Exception { f.setFloat(o, v); }
                        public static float getFloat(Field f, Object o) throws Exception { return f.getFloat(o); }
                        /** 분기(스택 맵 프레임)가 있는 메서드 안의 setLong — 값을 잠시 두는 지역 칸이 검증을 통과하는지. */
                        public static long setLongInLoop(Field f, Object o, long from, int n) throws Exception {
                            long last = from;
                            for (int i = 0; i < n; i++) {
                                last = from + i;
                                if ((i & 1) == 0) f.setLong(o, last); else f.setDouble(o, last);
                            }
                            return last;
                        }
                        /** 예외 처리기가 덮는 setLong — 처리기 프레임에 지역 칸이 없어도 검증되는지(검토 권장 2). */
                        public static String setLongInTry(Field f, Object o, long v) {
                            try {
                                f.setLong(o, v);
                                return "ok";
                            } catch (IllegalArgumentException | IllegalAccessException e) {
                                return "caught " + e.getClass().getSimpleName();
                            }
                        }
                        public static MethodHandle getter(Class<?> c, String n, Class<?> t) throws Exception { return MethodHandles.lookup().findGetter(c, n, t); }
                        public static MethodHandle setter(Class<?> c, String n, Class<?> t) throws Exception { return MethodHandles.lookup().findSetter(c, n, t); }
                        public static MethodHandle unreflectGetter(Field f) throws Exception { return MethodHandles.lookup().unreflectGetter(f); }
                        public static MethodHandle unreflectSetter(Field f) throws Exception { return MethodHandles.lookup().unreflectSetter(f); }
                        public static Object varHandle(Class<?> c, String n) throws Exception { return MethodHandles.lookup().findVarHandle(c, n, int.class); }
                        public static Object unreflectVarHandle(Field f) throws Exception { return MethodHandles.lookup().unreflectVarHandle(f); }
                        public static Object vhGet(Object h, Object o) { return ((java.lang.invoke.VarHandle) h).get(o); }
                        public static int vhGetInt(Object h, Object o) { return (int) ((java.lang.invoke.VarHandle) h).getAcquire(o); }
                        public static long vhWide(Object h, Object o) { return (long) ((java.lang.invoke.VarHandle) h).getVolatile(o); }
                        public static void vhSet(Object h, Object o, Object v) { ((java.lang.invoke.VarHandle) h).set(o, v); }
                        public static void vhSetInt(Object h, Object o, int v) { ((java.lang.invoke.VarHandle) h).setRelease(o, v); }
                        public static boolean vhCas(Object h, Object o, int a, int b) { return ((java.lang.invoke.VarHandle) h).compareAndSet(o, a, b); }
                        public static int vhArray(int[] a, int i) {
                            java.lang.invoke.VarHandle h = MethodHandles.arrayElementVarHandle(int[].class);
                            h.set(a, i, 7);
                            return (int) h.get(a, i);
                        }
                    }
                    """,
            // 생성자 super() 앞 인자 계산 안의 setLong 을 바이트코드로 만드는 바탕(자바 21 원문으로는 super 앞에 문장을 못 쓴다)
            "fx.Base", """
                    package fx;
                    public class Base {
                        public final long v;
                        public Base(long v) { this.v = v; }
                    }
                    """,
            "fx.Nms", """
                    package fx;
                    import java.lang.reflect.Field;
                    import net.minecraft.zy.Mob;
                    import net.minecraft.zy.Zombie;
                    public class Nms {
                        public static int read(Zombie z) throws Exception { return Mob.class.getDeclaredField("hurtTime").getInt(z); }
                        public static void write(Mob m, int v) throws Exception { Mob.class.getDeclaredField("hurtTime").setInt(m, v); }
                        public static Object boxed(Mob m) throws Exception { return Mob.class.getDeclaredField("hurtTime").get(m); }
                        public static int direct(Mob m) { return m.hurtTime; }
                        public static double wide(Mob m) {
                            m.age += 2;
                            m.speed = m.speed * 2;
                            m.scale = m.scale + 1;
                            return m.age + m.speed + m.scale;
                        }
                        public static int guarded(Mob m) throws Exception { return Mob.class.getDeclaredField("guarded").getInt(m); }
                        public static int guardedOpened(Mob m) throws Exception {
                            Field f = Mob.class.getDeclaredField("guarded");
                            f.setAccessible(true);
                            return f.getInt(m);
                        }
                        public static java.lang.invoke.MethodHandle getter() throws Exception {
                            return java.lang.invoke.MethodHandles.lookup().findGetter(Zombie.class, "hurtTime", int.class);
                        }
                    }
                    """,
            "fx.Own", "package fx;\npublic class Own { public int hurtTime = 3; }\n");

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
        shim = new URLClassLoader(new URL[] {shimDir.toUri().toURL()}, NmsFieldReflectTest.class.getClassLoader());
        symbols = new NmsSymbols(shim);
        NmsFieldMirrors.use(symbols);

        Map<String, String> src = new HashMap<>(SHIM);
        src.putAll(PLUGIN);
        Path compiled = JarCompiler.jar(tmp.resolve("compiled.jar"), "name: Reflecty\nversion: '1'\nmain: fx.Util\n", src, Set.of("net.minecraft.", "zygen."));
        classes = new HashMap<>(NmsLinkerTest.read(compiled));
        classes.put("fx.PreSuper", preSuper());
    }

    /** {@code class PreSuper extends Base { PreSuper(Field f, Object o, long v) { super((f.setLong(o, v), v)); } }} — 스택에 초기화 전 this 가 있는 채로 setLong. */
    static byte[] preSuper() {
        org.objectweb.asm.ClassWriter cw = new org.objectweb.asm.ClassWriter(org.objectweb.asm.ClassWriter.COMPUTE_MAXS);
        cw.visit(org.objectweb.asm.Opcodes.V21, org.objectweb.asm.Opcodes.ACC_PUBLIC, "fx/PreSuper", null, "fx/Base", null);
        var mv = cw.visitMethod(org.objectweb.asm.Opcodes.ACC_PUBLIC, "<init>", "(Ljava/lang/reflect/Field;Ljava/lang/Object;J)V", null, new String[] {"java/lang/Exception"});
        mv.visitCode();
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 0);   // [uninitializedThis]
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 1);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.ALOAD, 2);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.LLOAD, 3);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKEVIRTUAL, "java/lang/reflect/Field", "setLong", "(Ljava/lang/Object;J)V", false);
        mv.visitVarInsn(org.objectweb.asm.Opcodes.LLOAD, 3);
        mv.visitMethodInsn(org.objectweb.asm.Opcodes.INVOKESPECIAL, "fx/Base", "<init>", "(J)V", false);
        mv.visitInsn(org.objectweb.asm.Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    @AfterAll
    static void restore() { NmsFieldMirrors.use(NmsSymbols.RUNTIME); }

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
                    byte[] x = t.transform(n -> classes.get(n.replace('/', '.')), name.replace('.', '/'), b);   // jar 없이 — 서버가 주는 클래스 파일 읽기로만
                    if (x != null) b = x;
                    c = defineClass(name, b, 0, b.length);
                }
                return c != null ? c : super.loadClass(name, resolve);
            }
        }
    }

    static Loader loader;

    @BeforeEach
    void fresh() throws Exception {
        Set<String> own = new java.util.HashSet<>();
        for (String n : classes.keySet()) own.add(n.replace('.', '/'));
        loader = new Loader(new NmsClassTransformer("Reflecty", own, NmsClassTransformer.Options.DEFAULT, symbols, null));
        calls().clear();
        probe().getField("hurt").setInt(null, 5);
        NmsFieldMirrors.resetWarnings();
    }

    static Class<?> probe() throws Exception { return shim.loadClass("zygen.Probe"); }

    @SuppressWarnings("unchecked")
    static List<String> calls() throws Exception { return (List<String>) probe().getField("calls").get(null); }

    static int hurt() throws Exception { return probe().getField("hurt").getInt(null); }

    static Class<?> mobClass() throws Exception { return shim.loadClass("net.minecraft.zy.Mob"); }

    static Object mob(String cls) throws Exception { return shim.loadClass("net.minecraft.zy." + cls).getConstructor().newInstance(); }

    static Field field(String name) throws Exception { return mobClass().getDeclaredField(name); }

    static Object call(String cls, String name, Object... args) throws Throwable {
        for (Method m : loader.loadClass(cls).getMethods()) {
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

    @Test
    void mirrorsAreRealFieldsLikePaper() throws Exception {
        Field f = field("hurtTime");
        assertEquals(int.class, f.getType());
        assertEquals(Modifier.PUBLIC, f.getModifiers());
        assertEquals(Modifier.PROTECTED, field("guarded").getModifiers());
        assertTrue(List.of(mobClass().getDeclaredFields()).stream().anyMatch(x -> x.getName().equals("hurtMarked")));
    }

    @Test
    void fieldGetAndSetInAHelperWithoutNmsNamesGoThroughTheAccessor() throws Throwable {
        Object z = mob("Zombie");
        Field f = field("hurtTime");
        assertEquals(5, call("fx.Util", "getInt", f, z));
        assertEquals(5, call("fx.Util", "get", f, z), "Field.get 은 상자에 담은 접근자 값");
        assertEquals(5L, call("fx.Util", "getLong", f, z), "넓히기(int → long)");
        assertEquals(5.0, call("fx.Util", "getDouble", f, z));
        call("fx.Util", "setInt", f, z, 9);
        assertEquals(9, hurt());
        call("fx.Util", "setByte", f, z, (byte) 3);
        assertEquals(3, hurt(), "넓히기(byte → int)");
        call("fx.Util", "set", f, z, (short) 6);
        assertEquals(6, hurt(), "상자 풀기 + 넓히기(Short → int)");
        assertEquals(List.of("get Zombie", "get Zombie", "get Zombie", "get Zombie", "set 9", "set 3", "set 6"), calls());
        // 리다이렉트가 아닌 필드·플러그인 자기 필드는 그대로
        assertEquals(1, call("fx.Util", "getInt", field("other"), z));
        Object own = loader.loadClass("fx.Own").getConstructor().newInstance();
        assertEquals(3, call("fx.Util", "getInt", own.getClass().getField("hurtTime"), own));
        assertEquals(List.of("get Zombie", "get Zombie", "get Zombie", "get Zombie", "set 9", "set 3", "set 6"), calls());
    }

    @Test
    void wideFieldsGoThroughTheAccessorByReflectionAndDirectAccess() throws Throwable {
        Class<?> p = probe();
        p.getField("age").setLong(null, 40L);
        p.getField("speed").setDouble(null, 0.25);
        p.getField("scale").setFloat(null, 1.5F);
        Object z = mob("Zombie");
        assertEquals(40L, call("fx.Util", "getLong", field("age"), z));
        assertEquals(0.25, call("fx.Util", "getDouble", field("speed"), z));
        assertEquals(1.5F, call("fx.Util", "getFloat", field("scale"), z));
        call("fx.Util", "setLong", field("age"), z, 7L);
        call("fx.Util", "setDouble", field("speed"), z, 2.5);
        call("fx.Util", "setLong", field("speed"), z, 3L);
        call("fx.Util", "setLong", field("scale"), z, 9L);
        call("fx.Util", "setFloat", field("scale"), z, 4.5F);
        assertEquals(List.of("age 7", "speed 2.5", "speed 3.0", "scale 9.0", "scale 4.5"), calls(), "setLong 은 double·float 필드로 넓혀 접근자에");
        // JVM 이 거절하는 좁히기(setDouble → float 필드)는 원래 호출이 던지고 접근자에 가지 않는다(Paper 와 같다)
        assertThrows(IllegalArgumentException.class, () -> call("fx.Util", "setDouble", field("scale"), z, 1.0));
        assertEquals(5, calls().size());
        // 분기 있는 메서드: 지역 칸이 검증을 통과하고 값마다 접근자로
        assertEquals(12L, call("fx.Util", "setLongInLoop", field("speed"), z, 10L, 3));
        assertEquals(List.of("speed 10.0", "speed 11.0", "speed 12.0"), calls().subList(5, 8));
        // 예외 처리기 안: 성공하면 접근자로, 원래 호출이 던지면(좁히기 long → int) 처리기가 받고 접근자에 안 간다
        assertEquals("ok", call("fx.Util", "setLongInTry", field("age"), z, 21L));
        assertEquals("caught IllegalArgumentException", call("fx.Util", "setLongInTry", field("hurtTime"), z, 1L));
        assertEquals(List.of("age 21"), calls().subList(8, calls().size()));
        // 생성자 super() 앞: 초기화 전 this 가 스택에 있어도 지역 칸 쓰기가 검증되고 접근자로 간다
        Object made = loader.loadClass("fx.PreSuper").getConstructor(Field.class, Object.class, long.class).newInstance(field("age"), z, 33L);
        assertEquals(33L, made.getClass().getField("v").getLong(made));
        assertEquals("age 33", calls().get(calls().size() - 1));
        // GETFIELD·PUTFIELD(범주 2 값)
        calls().clear();
        p.getField("age").setLong(null, 1L);
        p.getField("speed").setDouble(null, 0.5);
        p.getField("scale").setFloat(null, 2F);
        assertEquals(3L + 1.0 + 3.0, call("fx.Nms", "wide", mob("Mob")));
        assertEquals(List.of("age 3", "speed 1.0", "scale 3.0"), calls());
    }

    @Test
    void nmsHintClassesAndDirectAccessUseTheAccessorWithTheMirrorDeclared() throws Throwable {
        assertEquals(5, call("fx.Nms", "read", mob("Zombie")));
        call("fx.Nms", "write", mob("Mob"), 7);
        assertEquals(7, call("fx.Nms", "boxed", mob("Mob")));
        assertEquals(7, call("fx.Nms", "direct", mob("Zombie")), "거울이 있어도 GETFIELD 는 색인 먼저 — 접근자");
        assertEquals(List.of("get Zombie", "set 7", "get Mob", "get Zombie"), calls());
        MethodHandle g = (MethodHandle) call("fx.Nms", "getter");
        assertEquals(7, (int) g.invoke(mob("Zombie")), "NMS 힌트 클래스의 findGetter 다리도 접근자");
    }

    @Test
    void readOnlyRedirectsReadTheAccessorAndRefuseWrites() throws Throwable {
        Object m = mob("Mob");
        Field f = field("hurtMarked");
        assertEquals(true, call("fx.Util", "getBoolean", f, m), "거울은 false, 접근자는 true");
        Throwable t = assertThrows(Throwable.class, () -> call("fx.Util", "setBoolean", f, m, false));
        assertInstanceOf(UnsupportedNmsCall.class, t, t::toString);
        // 핸들을 만드는 것은 된다(ProtocolLib 은 읽기만 할 때도 쓰기 핸들을 함께 만든다) — 거절은 실제로 쓸 때
        MethodHandle s = (MethodHandle) call("fx.Util", "setter", mobClass(), "hurtMarked", boolean.class);
        MethodHandle u = (MethodHandle) call("fx.Util", "unreflectSetter", f);
        assertThrows(UnsupportedNmsCall.class, () -> s.invoke(m, false));
        assertThrows(UnsupportedNmsCall.class, () -> u.invoke(m, false));
        assertEquals(true, call("fx.Util", "getBoolean", f, m), "거절한 쓰기는 값을 바꾸지 않는다");
    }

    @Test
    void accessChecksStayTheOriginalCalls() throws Throwable {
        Object m = mob("Mob");
        assertThrows(IllegalAccessException.class, () -> call("fx.Nms", "guarded", m), "protected 를 하위 클래스가 아닌 곳에서 — Paper 와 같은 예외");
        assertEquals(List.of(), calls(), "원래 호출이 던지면 접근자에 닿지 않는다");
        assertEquals(8, call("fx.Nms", "guardedOpened", m), "setAccessible 뒤에는 접근자 값");
        assertThrows(NullPointerException.class, () -> call("fx.Util", "getInt", field("hurtTime"), null), "인스턴스 필드에 null — 원래 호출의 예외");
        assertThrows(IllegalArgumentException.class, () -> call("fx.Util", "getInt", field("hurtTime"), "not a mob"));
        assertEquals(List.of("guarded"), calls());
    }

    @Test
    void methodHandlesBridgeToTheAccessor() throws Throwable {
        Object z = mob("Zombie");
        MethodHandle g = (MethodHandle) call("fx.Util", "getter", shim.loadClass("net.minecraft.zy.Zombie"), "hurtTime", int.class);
        assertEquals(5, (int) g.invoke(z));
        MethodHandle s = (MethodHandle) call("fx.Util", "setter", mobClass(), "hurtTime", int.class);
        s.invoke(z, 11);
        assertEquals(11, hurt());
        MethodHandle ug = (MethodHandle) call("fx.Util", "unreflectGetter", field("hurtTime"));
        assertEquals(11, (int) ug.invoke(z));
        MethodHandle us = (MethodHandle) call("fx.Util", "unreflectSetter", field("hurtTime"));
        us.invoke(z, 12);
        assertEquals(12, hurt());
        assertEquals(List.of("get Zombie", "set 11", "get Zombie", "set 12"), calls());
        MethodHandle og = (MethodHandle) call("fx.Util", "getter", mobClass(), "other", int.class);
        assertEquals(1, (int) og.invoke(z), "리다이렉트가 아닌 필드의 핸들은 그대로");
    }

    @Test
    void varHandleReadsAndWritesGoThroughTheAccessor() throws Throwable {
        Object z = mob("Zombie");
        VarHandle h = (VarHandle) call("fx.Util", "varHandle", mobClass(), "hurtTime");
        assertEquals(int.class, h.varType());
        assertEquals(List.of(mobClass()), h.coordinateTypes());
        assertEquals(5, call("fx.Util", "vhGet", h, z));
        assertEquals(5, call("fx.Util", "vhGetInt", h, z));
        assertEquals(5L, call("fx.Util", "vhWide", h, z), "넓히기(int → long)");
        assertEquals(5, call("fx.HandleUser", "read", h, z), "만든 클래스와 쓰는 클래스가 다르다");
        call("fx.Util", "vhSet", h, z, 9);
        assertEquals(9, hurt());
        VarHandle u = (VarHandle) call("fx.Util", "unreflectVarHandle", field("hurtTime"));
        call("fx.Util", "vhSetInt", u, z, 4);
        assertEquals(4, hurt());
        assertEquals(List.of("get Zombie", "get Zombie", "get Zombie", "get Zombie", "set 9", "set 4"), calls());
        assertThrows(ClassCastException.class, () -> call("fx.Util", "vhGet", h, "not a mob"));
        // 견주고 바꾸기와, 변환되지 않은 코드의 접근은 거울을 조용히 만지지 않고 거절한다
        assertInstanceOf(UnsupportedNmsCall.class, assertThrows(Throwable.class, () -> call("fx.Util", "vhCas", h, z, 4, 5)));
        assertThrows(UnsupportedNmsCall.class, () -> h.get(z));
        assertEquals(4, hurt());
        // 리다이렉트가 아닌 필드와 배열 핸들은 그대로
        Object other = call("fx.Util", "varHandle", mobClass(), "other");
        assertEquals(1, call("fx.Util", "vhGet", other, z));
        call("fx.Util", "vhSetInt", other, z, 2);
        assertTrue((boolean) call("fx.Util", "vhCas", other, z, 2, 3));
        assertEquals(3, call("fx.Util", "vhGet", other, z));
        assertEquals(7, call("fx.Util", "vhArray", new int[2], 1));
    }

    @Test
    void aMissingAccessorFailsOnlyItsOwnField() throws Throwable {
        Object m = mob("Mob");
        Throwable t = assertThrows(Throwable.class, () -> call("fx.Util", "getInt", field("broken"), m));
        assertInstanceOf(IllegalStateException.class, t, "거울 기본값을 조용히 주지 않는다: " + t);
        assertEquals(1, call("fx.Util", "getInt", field("other"), m), "같은 클래스의 다른 필드는 그대로");
        assertEquals(5, call("fx.Util", "getInt", field("hurtTime"), m));
    }

    @Test
    void concurrentReflectiveWritesAreNotLost() throws Throwable {
        Object m = mob("Mob");
        Field f = field("hurtTime");
        Method set = loader.loadClass("fx.Util").getMethod("setInt", Field.class, Object.class, int.class);
        int n = 5_000;
        List<Throwable> errors = Collections.synchronizedList(new ArrayList<>());
        Thread[] ts = new Thread[2];
        for (int k = 0; k < 2; k++) {
            int base = k * n;
            ts[k] = new Thread(() -> {
                try {
                    for (int i = 0; i < n; i++) set.invoke(null, f, m, base + i);
                } catch (Throwable t) {
                    errors.add(t);
                }
            });
            ts[k].start();
        }
        for (Thread t : ts) t.join();
        assertEquals(List.of(), errors);
        // 걸개는 거울을 다시 읽지 않고 넘긴 값을 그대로 보낸다 — 2n 개의 값이 하나도 빠지거나 겹치지 않는다
        List<String> got = new ArrayList<>(calls());
        Collections.sort(got);
        List<String> want = new ArrayList<>();
        for (int i = 0; i < 2 * n; i++) want.add("set " + i);
        Collections.sort(want);
        assertEquals(want, got);
    }
}
