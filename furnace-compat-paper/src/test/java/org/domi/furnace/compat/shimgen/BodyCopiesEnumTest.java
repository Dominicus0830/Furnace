package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.StringReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.domi.furnace.tools.extract.SigTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 몸통 복사: 껍데기 열거형 상수를 Paper 정적 초기화의 인자 그대로 Paper 생성자로 만든다.
 * P.H = new P("H", 0, String.valueOf(2), 2), P.V = new P("V", 1, "v", 7), P.Z = new P("Z", 2, "z", Integer.parseInt("x"))(던짐 → 빈 인자로 만든 상수).
 * 생성자가 살아 있으니 인스턴스 필드를 읽는 label()·n() 도 옮겨진다.
 */
class BodyCopiesEnumTest {

    @TempDir
    Path tmp;

    static final String P = "net/minecraft/zz/P";
    static final String CTOR = "(Ljava/lang/String;ILjava/lang/String;I)V";

    static final String PAPER = String.join("\n",
            "#furnace-sig-table\t2\tpaper-server-test",
            "C\t16433\t" + P + "\tjava/lang/Enum\t-\tLjava/lang/Enum<L" + P + ";>;\t-",
            "F\t16409\t" + P + "\tH\tL" + P + ";\t-",
            "F\t16409\t" + P + "\tV\tL" + P + ";\t-",
            "F\t16409\t" + P + "\tZ\tL" + P + ";\t-",
            "F\t18\t" + P + "\tlabel\tLjava/lang/String;\t-",
            "F\t18\t" + P + "\tn\tI\t-",
            "M\t2\t" + P + "\t<init>\t" + CTOR + "\t(Ljava/lang/String;I)V",
            "M\t1\t" + P + "\tlabel\t()Ljava/lang/String;\t-",
            "M\t1\t" + P + "\tn\t()I\t-",
            "M\t9\t" + P + "\tvalueOf\t(Ljava/lang/String;)L" + P + ";\t-",
            "M\t9\t" + P + "\tvalues\t()[L" + P + ";\t-",
            "E\t" + P + "\tH,V,Z",
            "");

    static final String EMPTY = "#furnace-sig-table\t2\tempty\n";

    @Test
    void enumConstantsUsePaperArguments() throws Exception {
        Path compat = tmp.resolve("compat");
        Files.createDirectories(compat);
        FullShells g = new FullShells(table(PAPER), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        BodyCopies c = BodyCopies.apply(g, out, paperJar());

        assertEquals(3, c.copiedEnumConsts, c.index());
        assertTrue(c.index().contains(P + "#<init>" + CTOR), c.index());
        assertTrue(c.index().contains(P + "#label()Ljava/lang/String;"), c.index());

        Path dir = tmp.resolve("shells");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        int failedBefore = org.domi.furnace.compat.nms.NmsShell.staticValueFailures();
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> p = Class.forName("net.minecraft.zz.P", true, cl);
            Object[] values = (Object[]) p.getMethod("values").invoke(null);
            assertEquals(3, values.length);
            Object h = p.getField("H").get(null), v = p.getField("V").get(null), z = p.getField("Z").get(null);
            assertEquals(List.of(h, v, z), List.of(values));
            assertEquals(1, ((Enum<?>) v).ordinal());
            assertEquals("2", p.getMethod("label").invoke(h));
            assertEquals(2, p.getMethod("n").invoke(h));
            assertEquals("v", p.getMethod("label").invoke(v));
            assertEquals(7, p.getMethod("n").invoke(v));
            assertEquals("Z", ((Enum<?>) z).name(), "인자 계산이 던져도 상수는 있다");
            assertNull(p.getMethod("label").invoke(z), "던진 상수는 빈 인자로 만든다");
            assertEquals(z, p.getMethod("valueOf", String.class).invoke(null, "Z"));
        }
        assertEquals(failedBefore + 1, org.domi.furnace.compat.nms.NmsShell.staticValueFailures());
    }

    static final String Q = "net/minecraft/zz/Q";
    static final String QCTOR = "(Ljava/lang/String;ILjava/lang/String;)V";

    /**
     * 상수마다 몸통이 있는 열거형(2026-12-22): Q.A = new Q$1("A", 0, "a") { act() = 1 }, Q.B = new Q$2("B", 1, "b") { act() = 2 }. 상수가 몸통 클래스의
     * 객체가 되어 상수별 답이 나오고, 이름·서수·선언 클래스·필드는 그대로다.
     */
    @Test
    void constantsWithBodiesBecomeTheirBodyClasses() throws Exception {
        Path compat = tmp.resolve("compat");
        Files.createDirectories(compat);
        String l = "L" + Q + ";";
        List<String> lines = new java.util.ArrayList<>(List.of("#furnace-sig-table\t2\tpaper-server-test",
                "C\t17441\t" + Q + "\tjava/lang/Enum\t-\tLjava/lang/Enum<" + l + ">;\t-",
                "F\t16409\t" + Q + "\tA\t" + l + "\t-", "F\t16409\t" + Q + "\tB\t" + l + "\t-", "F\t18\t" + Q + "\tlabel\tLjava/lang/String;\t-",
                "M\t0\t" + Q + "\t<init>\t" + QCTOR + "\t-", "M\t1\t" + Q + "\tlabel\t()Ljava/lang/String;\t-", "M\t1025\t" + Q + "\tact\t()I\t-",
                "M\t9\t" + Q + "\tvalueOf\t(Ljava/lang/String;)" + l + "\t-", "M\t9\t" + Q + "\tvalues\t()[" + l + "\t-", "E\t" + Q + "\tA,B"));
        for (int i = 1; i <= 2; i++) {
            lines.add("C\t16432\t" + Q + "$" + i + "\t" + Q + "\t-\t-\t-");
            lines.add("M\t0\t" + Q + "$" + i + "\t<init>\t" + QCTOR + "\t-");
            lines.add("M\t1\t" + Q + "$" + i + "\tact\t()I\t-");
        }
        FullShells g = new FullShells(table(String.join("\n", lines) + "\n"), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        BodyCopies c = BodyCopies.apply(g, out, bodyEnumJar());
        assertEquals(2, c.copiedEnumConsts, c.index());

        Path dir = tmp.resolve("shells");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> q = Class.forName("net.minecraft.zz.Q", true, cl);
            Object[] values = (Object[]) q.getMethod("values").invoke(null);
            assertEquals(List.of("A:0:a:1", "B:1:b:2"), java.util.Arrays.stream(values).map(v -> {
                try {
                    return ((Enum<?>) v).name() + ":" + ((Enum<?>) v).ordinal() + ":" + q.getMethod("label").invoke(v) + ":" + q.getMethod("act").invoke(v);
                } catch (ReflectiveOperationException e) {
                    return e.toString();
                }
            }).toList());
            assertEquals("net.minecraft.zz.Q$1", values[0].getClass().getName());
            assertEquals(q, ((Enum<?>) values[0]).getDeclaringClass());
            assertEquals(values[1], q.getMethod("valueOf", String.class).invoke(null, "B"));
        }
    }

    private Path bodyEnumJar() throws Exception {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER | Opcodes.ACC_ABSTRACT | Opcodes.ACC_ENUM, Q, null, "java/lang/Enum", null);
        for (String f : List.of("A", "B")) cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_ENUM, f, "L" + Q + ";", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "label", "Ljava/lang/String;", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(0, "<init>", QCTOR, null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ILOAD, 2);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>", "(Ljava/lang/String;I)V", false);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitFieldInsn(Opcodes.PUTFIELD, Q, "label", "Ljava/lang/String;");
        done(mv, Opcodes.RETURN);
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "label", "()Ljava/lang/String;", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, Q, "label", "Ljava/lang/String;");
        done(mv, Opcodes.ARETURN);
        cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT, "act", "()I", null, null).visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        mv.visitCode();
        Map<String, byte[]> classes = new java.util.TreeMap<>();
        for (int i = 0; i < 2; i++) {
            String body = Q + "$" + (i + 1), name = i == 0 ? "A" : "B";
            mv.visitTypeInsn(Opcodes.NEW, body);
            mv.visitInsn(Opcodes.DUP);
            mv.visitLdcInsn(name);
            mv.visitInsn(Opcodes.ICONST_0 + i);
            mv.visitLdcInsn(name.toLowerCase(java.util.Locale.ROOT));
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, body, "<init>", QCTOR, false);
            mv.visitFieldInsn(Opcodes.PUTSTATIC, Q, name, "L" + Q + ";");
            classes.put(body, bodyClass(body, i + 1));
        }
        done(mv, Opcodes.RETURN);
        cw.visitEnd();
        classes.put(Q, cw.toByteArray());
        return jar("body-enum.jar", classes);
    }

    private static byte[] bodyClass(String body, int answer) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_FINAL | Opcodes.ACC_SUPER | Opcodes.ACC_ENUM, body, null, Q, null);
        MethodVisitor mv = cw.visitMethod(0, "<init>", QCTOR, null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ILOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, Q, "<init>", QCTOR, false);
        done(mv, Opcodes.RETURN);
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "act", "()I", null, null);
        mv.visitCode();
        mv.visitInsn(Opcodes.ICONST_0 + answer);
        done(mv, Opcodes.IRETURN);
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void done(MethodVisitor mv, int ret) {
        mv.visitInsn(ret);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private Path paperJar() throws Exception {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER | Opcodes.ACC_FINAL | Opcodes.ACC_ENUM, P, "Ljava/lang/Enum<L" + P + ";>;", "java/lang/Enum", null);
        for (String f : List.of("H", "V", "Z")) cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC | Opcodes.ACC_FINAL | Opcodes.ACC_ENUM, f, "L" + P + ";", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "label", "Ljava/lang/String;", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "n", "I", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PRIVATE, "<init>", CTOR, null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ILOAD, 2);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>", "(Ljava/lang/String;I)V", false);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitFieldInsn(Opcodes.PUTFIELD, P, "label", "Ljava/lang/String;");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ILOAD, 4);
        mv.visitFieldInsn(Opcodes.PUTFIELD, P, "n", "I");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        mv.visitCode();
        constant(mv, "H", 0, () -> {
            mv0.visitInsn(Opcodes.ICONST_2);
            mv0.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/String", "valueOf", "(I)Ljava/lang/String;", false);
            mv0.visitInsn(Opcodes.ICONST_2);
        });
        constant(mv, "V", 1, () -> {
            mv0.visitLdcInsn("v");
            mv0.visitIntInsn(Opcodes.BIPUSH, 7);
        });
        constant(mv, "Z", 2, () -> {
            mv0.visitLdcInsn("z");
            mv0.visitLdcInsn("x");
            mv0.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Integer", "parseInt", "(Ljava/lang/String;)I", false);
        });
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        for (String[] m : new String[][] {{"label", "Ljava/lang/String;", "ARETURN"}, {"n", "I", "IRETURN"}}) {
            mv = cw.visitMethod(Opcodes.ACC_PUBLIC, m[0], "()" + m[1], null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitFieldInsn(Opcodes.GETFIELD, P, m[0], m[1]);
            mv.visitInsn(m[2].equals("ARETURN") ? Opcodes.ARETURN : Opcodes.IRETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
        }
        cw.visitEnd();
        return jar("paper.jar", Map.of(P, cw.toByteArray()));
    }

    private MethodVisitor mv0;

    private void constant(MethodVisitor mv, String name, int ord, Runnable args) {
        mv0 = mv;
        mv.visitTypeInsn(Opcodes.NEW, P);
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn(name);
        mv.visitInsn(Opcodes.ICONST_0 + ord);
        args.run();
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, P, "<init>", CTOR, false);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, P, name, "L" + P + ";");
    }

    private Path jar(String name, Map<String, byte[]> classes) throws Exception {
        Path jar = tmp.resolve(name);
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (var e : classes.entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey() + ".class"));
                z.write(e.getValue());
                z.closeEntry();
            }
        }
        return jar;
    }

    static SigTable table(String text) throws Exception {
        return SigTable.read(new BufferedReader(new StringReader(text)));
    }
}
