package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.StringReader;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.domi.furnace.compat.nms.NmsShell;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.tools.extract.SigTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 생성자 필드 채우기(CtorFills): 손 shim 에 없는 Paper 인스턴스 필드를 손 생성자가 Paper 생성자 조각으로 넣는다.
 * 가짜 Paper jar 와 손 shim 으로 세 방식(A 같은 인자 · E 열거형 상수 인자 · C 클래스 상수)과 거절(바뀌는 형식·생성자 밖 쓰기·this(…) 뒤 덮어쓰기)을
 * 만들고, 실제 JVM 에서 손 객체의 필드 값이 Paper 생성자가 넣었을 값과 같은지, 그 필드를 읽는 껍데기 몸통이 옮겨지는지 본다.
 */
class BodyCopiesCtorFillsTest {

    @TempDir
    Path tmp;

    static final String P = "net/minecraft/zz/";
    static final String V = P + "V";     // A: 손 (I)V = Paper (I)V
    static final String E = P + "E";     // E: 손 열거형 (String,int), Paper (String,int,int,String)
    static final String W = P + "W";     // C: 손 (Object)V, Paper (I)V·()V 둘 다 limit = 64
    static final String D = P + "D";     // 거절: this(…) 뒤 덮어쓰기
    static final String F = P + "F";     // A: 조각이 던짐(0 으로 나누기) → 필드만 빈 채
    static final String S = P + "S";     // 껍데기: 필드 읽기 몸통들
    static final String EMPTY = "#furnace-sig-table\t2\tempty\n";

    static final String TABLE = String.join("\n",
            "#furnace-sig-table\t2\tpaper-server-test",
            "C\t33\t" + S + "\tjava/lang/Object\t-\t-\t-",
            "M\t9\t" + S + "\ttwice\t(L" + V + ";)I\t-",
            "M\t9\t" + S + "\tlabel\t(L" + V + ";)Ljava/lang/String;\t-",
            "M\t9\t" + S + "\tcode\t(L" + E + ";)I\t-",
            "M\t9\t" + S + "\ttag\t(L" + E + ";)Ljava/lang/String;\t-",
            "M\t9\t" + S + "\tlimit\t(L" + W + ";)I\t-",
            "M\t9\t" + S + "\tdx\t(L" + D + ";)I\t-",
            "M\t9\t" + S + "\tfv\t(L" + F + ";)I\t-",
            "M\t9\t" + S + "\titems\t(L" + V + ";)Ljava/util/List;\t-",
            "");

    @Test
    void fillsProvableFieldsWithPaperConstructorValues() throws Exception {
        Path compat = tmp.resolve("compat");
        handClasses(compat);
        FullShells g = new FullShells(table(TABLE), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        int failedBefore = NmsShell.ctorValueFailures();
        BodyCopies c = BodyCopies.apply(g, out, paperJar());

        assertEquals(Set.of(V + "\ttwice\tI", V + "\tlabel\tLjava/lang/String;", E + "\tcode\tI", E + "\ttag\tLjava/lang/String;", W + "\tlimit\tI", F + "\tv\tI"),
                c.ctorFilledFields, c.ctorFillSummary());
        assertEquals(Map.of('A', 3, 'C', 1, 'E', 2), c.ctorFillModes, c.ctorFillSummary());
        for (String m : List.of("twice", "label", "code", "tag", "limit", "fv")) assertTrue(c.index().contains(S + "#" + m + "("), m + "\n" + c.index());
        assertTrue(!c.index().contains(S + "#dx("), "this(…) 뒤 덮어쓰는 필드는 채우지 않는다");
        assertTrue(!c.index().contains(S + "#items("), "바뀌는 모음(List)은 채우지 않는다");
        assertTrue(c.ctorFillSummary().contains("a delegating Paper constructor writes the field again=1"), c.ctorFillSummary());
        assertTrue(c.ctorFillSummary().contains("value type not proven immutable=1"), c.ctorFillSummary());
        assertTrue(c.ctorFillSummary().contains("written outside its constructors=1"), c.ctorFillSummary());

        Path dir = tmp.resolve("shells");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL(), compat.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> s = Class.forName("net.minecraft.zz.S", true, cl);
            Class<?> v = Class.forName("net.minecraft.zz.V", true, cl);
            Object v21 = v.getConstructor(int.class).newInstance(21);
            assertEquals(42, s.getMethod("twice", v).invoke(null, v21), "A: Paper 조각 this.twice = x * 2");
            assertEquals("v", s.getMethod("label", v).invoke(null, v21));
            assertEquals(Modifier.FINAL, v.getDeclaredField("twice").getModifiers(), "Paper 접근 그대로");
            assertEquals(21, v.getField("raw").get(v21), "손 생성자 본래 일도 그대로");
            Object vd = v.getConstructor().newInstance();
            assertEquals(14, s.getMethod("twice", v).invoke(null, vd), "손 this(7) 생성자도 넘겨받은 생성자에서 채운다");
            assertThrows(NoSuchFieldException.class, () -> v.getDeclaredField("items"));
            assertThrows(NoSuchFieldException.class, () -> v.getDeclaredField("seen"));

            Class<?> e = Class.forName("net.minecraft.zz.E", true, cl);
            Object b = e.getField("B").get(null);
            assertEquals(20, s.getMethod("code", e).invoke(null, b), "E: Paper 정적 초기화가 B 에 넘긴 인자 20");
            assertEquals("b!", s.getMethod("tag", e).invoke(null, b));
            assertEquals(10, s.getMethod("code", e).invoke(null, e.getField("A").get(null)));

            Class<?> w = Class.forName("net.minecraft.zz.W", true, cl);
            assertEquals(64, s.getMethod("limit", w).invoke(null, w.getConstructor(Object.class).newInstance(new Object())), "C: 모든 Paper 생성자가 넣는 상수");

            Class<?> d = Class.forName("net.minecraft.zz.D", true, cl);
            Object d5 = d.getConstructor(int.class).newInstance(5);
            InvocationTargetException ite = assertThrows(InvocationTargetException.class, () -> s.getMethod("dx", d).invoke(null, d5));
            assertInstanceOf(UnsupportedNmsCall.class, ite.getCause());

            Class<?> f = Class.forName("net.minecraft.zz.F", true, cl);
            assertEquals(2, s.getMethod("fv", f).invoke(null, f.getConstructor(int.class).newInstance(5)));
            Object f0 = f.getConstructor(int.class).newInstance(0);   // Paper 조각 10 / 0 이 던져도 손 객체는 만들어진다
            assertEquals(0, s.getMethod("fv", f).invoke(null, f0), "던진 조각의 필드는 빈 채");
        }
        assertEquals(failedBefore + 1, NmsShell.ctorValueFailures());
    }

    // ───────────────────────── 손 shim ─────────────────────────

    private void handClasses(Path compat) throws Exception {
        // V: public int raw; V(int x) { raw = x; }  V() { this(7); }
        write(compat, V, "java/lang/Object", 0, cw -> {
            cw.visitField(Opcodes.ACC_PUBLIC, "raw", "I", null, null).visitEnd();
            MethodVisitor mv = ctor(cw, "(I)V", "java/lang/Object", "()V", 0);
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitVarInsn(Opcodes.ILOAD, 1);
            mv.visitFieldInsn(Opcodes.PUTFIELD, V, "raw", "I");
            end(mv);
            mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitIntInsn(Opcodes.BIPUSH, 7);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, V, "<init>", "(I)V", false);
            end(mv);
        });
        // E: enum { A, B } — 손 생성자는 이름·서수만
        write(compat, E, "java/lang/Enum", Opcodes.ACC_ENUM | Opcodes.ACC_FINAL, cw -> {
            enumConsts(cw, E, "(Ljava/lang/String;I)V", null);
            end(ctor(cw, "(Ljava/lang/String;I)V", "java/lang/Enum", "(Ljava/lang/String;I)V", 2));
        });
        // W: W(Object o) — Paper 에 없는 손 생성자(감싸개 꼴)
        write(compat, W, "java/lang/Object", 0, cw -> end(ctor(cw, "(Ljava/lang/Object;)V", "java/lang/Object", "()V", 0)));
        write(compat, D, "java/lang/Object", 0, cw -> end(ctor(cw, "(I)V", "java/lang/Object", "()V", 0)));
        write(compat, F, "java/lang/Object", 0, cw -> end(ctor(cw, "(I)V", "java/lang/Object", "()V", 0)));
    }

    // ───────────────────────── 가짜 Paper ─────────────────────────

    private Path paperJar() throws Exception {
        Map<String, byte[]> cls = new LinkedHashMap<>();
        // V: raw, private final int twice = x * 2, private final String label = "v", final List items = new ArrayList(), long seen(touch 가 씀)
        cls.put(V, build(V, "java/lang/Object", 0, cw -> {
            cw.visitField(Opcodes.ACC_PUBLIC, "raw", "I", null, null).visitEnd();
            cw.visitField(Opcodes.ACC_FINAL, "twice", "I", null, null).visitEnd();
            cw.visitField(Opcodes.ACC_FINAL, "label", "Ljava/lang/String;", null, null).visitEnd();
            cw.visitField(Opcodes.ACC_FINAL, "items", "Ljava/util/List;", "Ljava/util/List<Ljava/lang/String;>;", null).visitEnd();
            cw.visitField(0, "seen", "J", null, null).visitEnd();
            MethodVisitor mv = ctor(cw, "(I)V", "java/lang/Object", "()V", 0);
            put(mv, V, "raw", "I", m -> m.visitVarInsn(Opcodes.ILOAD, 1));
            put(mv, V, "twice", "I", m -> {
                m.visitVarInsn(Opcodes.ILOAD, 1);
                m.visitInsn(Opcodes.ICONST_2);
                m.visitInsn(Opcodes.IMUL);
            });
            put(mv, V, "label", "Ljava/lang/String;", m -> m.visitLdcInsn("v"));
            put(mv, V, "items", "Ljava/util/List;", m -> {
                m.visitTypeInsn(Opcodes.NEW, "java/util/ArrayList");
                m.visitInsn(Opcodes.DUP);
                m.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/ArrayList", "<init>", "()V", false);
            });
            end(mv);
            mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "touch", "()V", null, null);
            mv.visitCode();
            put(mv, V, "seen", "J", m -> m.visitInsn(Opcodes.LCONST_1));
            end(mv);
        }));
        cls.put(E, build(E, "java/lang/Enum", Opcodes.ACC_ENUM | Opcodes.ACC_FINAL, cw -> {
            cw.visitField(Opcodes.ACC_FINAL, "code", "I", null, null).visitEnd();
            cw.visitField(Opcodes.ACC_FINAL, "tag", "Ljava/lang/String;", null, null).visitEnd();
            enumConsts(cw, E, "(Ljava/lang/String;IILjava/lang/String;)V", new Object[][] {{10, "a"}, {20, "b"}});
            MethodVisitor mv = ctor(cw, "(Ljava/lang/String;IILjava/lang/String;)V", "java/lang/Enum", "(Ljava/lang/String;I)V", 2);
            put(mv, E, "code", "I", m -> m.visitVarInsn(Opcodes.ILOAD, 3));
            put(mv, E, "tag", "Ljava/lang/String;", m -> {   // 문자열 잇기(invokedynamic StringConcatFactory)
                m.visitVarInsn(Opcodes.ALOAD, 4);
                m.visitInvokeDynamicInsn("makeConcatWithConstants", "(Ljava/lang/String;)Ljava/lang/String;",
                        new org.objectweb.asm.Handle(Opcodes.H_INVOKESTATIC, "java/lang/invoke/StringConcatFactory", "makeConcatWithConstants",
                                "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/invoke/CallSite;", false),
                        "\u0001!");
            });
            end(mv);
        }));
        cls.put(W, build(W, "java/lang/Object", 0, cw -> {
            cw.visitField(Opcodes.ACC_FINAL, "limit", "I", null, null).visitEnd();
            for (String d : List.of("(I)V", "()V")) {
                MethodVisitor mv = ctor(cw, d, "java/lang/Object", "()V", 0);
                put(mv, W, "limit", "I", m -> m.visitIntInsn(Opcodes.BIPUSH, 64));
                end(mv);
            }
        }));
        // D: D(int a) { x = -1; }  D(int a, int b) { this(a); x = b; } — 넘긴 뒤 덮어씀
        cls.put(D, build(D, "java/lang/Object", 0, cw -> {
            cw.visitField(Opcodes.ACC_FINAL, "x", "I", null, null).visitEnd();
            MethodVisitor mv = ctor(cw, "(I)V", "java/lang/Object", "()V", 0);
            put(mv, D, "x", "I", m -> m.visitInsn(Opcodes.ICONST_M1));
            end(mv);
            mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(II)V", null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitVarInsn(Opcodes.ILOAD, 1);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, D, "<init>", "(I)V", false);
            put(mv, D, "x", "I", m -> m.visitVarInsn(Opcodes.ILOAD, 2));
            end(mv);
        }));
        // F: F(int x) { v = 10 / x; }
        cls.put(F, build(F, "java/lang/Object", 0, cw -> {
            cw.visitField(Opcodes.ACC_FINAL, "v", "I", null, null).visitEnd();
            MethodVisitor mv = ctor(cw, "(I)V", "java/lang/Object", "()V", 0);
            put(mv, F, "v", "I", m -> {
                m.visitIntInsn(Opcodes.BIPUSH, 10);
                m.visitVarInsn(Opcodes.ILOAD, 1);
                m.visitInsn(Opcodes.IDIV);
            });
            end(mv);
        }));
        cls.put(S, build(S, "java/lang/Object", 0, cw -> {
            for (String[] r : new String[][] {{"twice", V, "twice", "I"}, {"label", V, "label", "Ljava/lang/String;"}, {"code", E, "code", "I"},
                    {"tag", E, "tag", "Ljava/lang/String;"}, {"limit", W, "limit", "I"}, {"dx", D, "x", "I"}, {"fv", F, "v", "I"}, {"items", V, "items", "Ljava/util/List;"}}) {
                MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, r[0], "(L" + r[1] + ";)" + r[3], null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitFieldInsn(Opcodes.GETFIELD, r[1], r[2], r[3]);
                mv.visitInsn(org.objectweb.asm.Type.getType(r[3]).getOpcode(Opcodes.IRETURN));
                mv.visitMaxs(0, 0);
                mv.visitEnd();
            }
        }));
        Path jar = tmp.resolve("paper-ctor-fills.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (var e : cls.entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey() + ".class"));
                z.write(e.getValue());
                z.closeEntry();
            }
        }
        return jar;
    }

    // ───────────────────────── 도우미 ─────────────────────────

    /** 열거형 상수 A·B 와 <clinit>(인자 extra[i] 를 이름·서수 뒤에 싣는다). */
    private static void enumConsts(ClassWriter cw, String owner, String ctorDesc, Object[][] extra) {
        String[] names = {"A", "B"};
        for (String n : names) cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_ENUM, n, "L" + owner + ";", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        mv.visitCode();
        for (int i = 0; i < names.length; i++) {
            mv.visitTypeInsn(Opcodes.NEW, owner);
            mv.visitInsn(Opcodes.DUP);
            mv.visitLdcInsn(names[i]);
            mv.visitIntInsn(Opcodes.BIPUSH, i);
            if (extra != null) for (Object x : extra[i]) mv.visitLdcInsn(x);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, owner, "<init>", ctorDesc, false);
            mv.visitFieldInsn(Opcodes.PUTSTATIC, owner, names[i], "L" + owner + ";");
        }
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    /** 생성자 머리: ALOAD 0, (상위 인자 칸 1..n 그대로), INVOKESPECIAL 상위.<init>. 몸통을 이어 쓰고 end 로 닫는다. */
    private static MethodVisitor ctor(ClassWriter cw, String desc, String sup, String supDesc, int passArgs) {
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", desc, null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        if (passArgs == 2) {
            mv.visitVarInsn(Opcodes.ALOAD, 1);
            mv.visitVarInsn(Opcodes.ILOAD, 2);
        }
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, sup, "<init>", supDesc, false);
        return mv;
    }

    private static void put(MethodVisitor mv, String owner, String name, String desc, Consumer<MethodVisitor> value) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        value.accept(mv);
        mv.visitFieldInsn(Opcodes.PUTFIELD, owner, name, desc);
    }

    private static void end(MethodVisitor mv) {
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private static byte[] build(String name, String sup, int access, Consumer<ClassWriter> body) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER | access, name, null, sup, null);
        body.accept(cw);
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void write(Path root, String name, String sup, int access, Consumer<ClassWriter> body) throws Exception {
        Path p = root.resolve(name + ".class");
        Files.createDirectories(p.getParent());
        Files.write(p, build(name, sup, access, body));
    }

    static SigTable table(String text) throws Exception {
        return SigTable.read(new BufferedReader(new StringReader(text)));
    }
}
