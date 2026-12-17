package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.StringReader;
import java.lang.reflect.InvocationTargetException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.tools.extract.SigTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 몸통 복사 2차(값 없는 정적 필드): 가짜 Paper {@code <clinit>} 을 필드 조각으로 잘라 옮긴다.
 * A = 5(옮김), C = A + 1(앞 조각에 기댐, 옮김), M = new ArrayList()(바뀌는 모음 — 안 옮김), Bad = boom()(옮기지만 실행 때 던짐 → 잡혀서 빈 채,
 * 클래스 초기화는 이어짐), D = A > 0 ? 1 : 2(분기 — 안 옮김). get() 은 C 를 읽어 옮겨지고, readD() 는 D 가 비어 던지는 몸통으로 남는다.
 */
class BodyCopiesStaticsTest {

    @TempDir
    Path tmp;

    static final String T = "net/minecraft/zz/T";

    static final String PAPER = String.join("\n",
            "#furnace-sig-table\t2\tpaper-server-test",
            "C\t33\t" + T + "\tjava/lang/Object\t-\t-\t-",
            "F\t9\t" + T + "\tA\tI\t-",
            "F\t9\t" + T + "\tC\tI\t-",
            "F\t9\t" + T + "\tM\tLjava/util/List;\t-",
            "F\t9\t" + T + "\tBad\tI\t-",
            "F\t9\t" + T + "\tD\tI\t-",
            "M\t9\t" + T + "\tboom\t()I\t-",
            "M\t9\t" + T + "\tget\t()I\t-",
            "M\t9\t" + T + "\treadD\t()I\t-",
            "");

    static final String EMPTY = "#furnace-sig-table\t2\tempty\n";

    @Test
    void slicesStaticInitializerPerField() throws Exception {
        Path compat = tmp.resolve("compat");
        Files.createDirectories(compat);
        FullShells g = new FullShells(table(PAPER), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        BodyCopies c = BodyCopies.apply(g, out, paperJar());

        assertEquals(3, c.copiedStatics, "A·C·Bad\n" + c.index());
        assertTrue(c.index().contains(T + ".A:I"));
        assertTrue(c.index().contains(T + "#get()I"));
        assertTrue(!c.index().contains(T + "#readD()I"), "D 는 분기 조각이라 비어 있고 readD 는 던지는 몸통으로 남는다");

        Path dir = tmp.resolve("shells");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        int failedBefore = org.domi.furnace.compat.nms.NmsShell.staticValueFailures();
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> t = Class.forName("net.minecraft.zz.T", true, cl);   // Bad 조각이 던져도 초기화는 이어진다
            assertEquals(5, t.getField("A").get(null));
            assertEquals(6, t.getField("C").get(null));
            assertEquals(0, t.getField("Bad").get(null), "던진 조각의 필드는 빈 채");
            assertNull(t.getField("M").get(null), "바뀌는 모음은 옮기지 않는다");
            assertEquals(0, t.getField("D").get(null));
            assertEquals(6, t.getMethod("get").invoke(null));
            InvocationTargetException ite = assertThrows(InvocationTargetException.class, () -> t.getMethod("readD").invoke(null));
            assertInstanceOf(UnsupportedNmsCall.class, ite.getCause());
        }
        assertEquals(failedBefore + 1, org.domi.furnace.compat.nms.NmsShell.staticValueFailures());
    }

    static final String O = "net/minecraft/zz/O";
    static final String OI = O + "$I";

    /** 3차: 안쪽 클래스의 복사 몸통이 바깥의 private 필드를 읽는다 — Paper 와 같은 nest 속성을 붙여 실제 JVM 에서 돈다. */
    @Test
    void privateAccessInsideTheSameNest() throws Exception {
        String table = String.join("\n",
                "#furnace-sig-table\t2\tpaper-server-test",
                "C\t33\t" + O + "\tjava/lang/Object\t-\t-\t-",
                "F\t2\t" + O + "\tp\tI\t-",
                "M\t1\t" + O + "\t<init>\t()V\t-",
                "C\t33\t" + OI + "\tjava/lang/Object\t-\t-\t-",
                "M\t9\t" + OI + "\tread\t(L" + O + ";)I\t-",
                "");
        Path compat = tmp.resolve("compat");
        Files.createDirectories(compat);
        FullShells g = new FullShells(table(table), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        ClassWriter o = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        o.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, O, null, "java/lang/Object", null);
        o.visitNestMember(OI);
        o.visitField(Opcodes.ACC_PRIVATE, "p", "I", null, null).visitEnd();
        MethodVisitor mv = o.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_3);
        mv.visitFieldInsn(Opcodes.PUTFIELD, O, "p", "I");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        o.visitEnd();
        ClassWriter i = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        i.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, OI, null, "java/lang/Object", null);
        i.visitNestHost(O);
        mv = i.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "read", "(L" + O + ";)I", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, O, "p", "I");
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        i.visitEnd();
        Path jar = tmp.resolve("paper-nest.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (var e : Map.of(O, o.toByteArray(), OI, i.toByteArray()).entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey() + ".class"));
                z.write(e.getValue());
                z.closeEntry();
            }
        }
        BodyCopies c = BodyCopies.apply(g, out, jar);
        assertTrue(c.index().contains(OI + "#read(L" + O + ";)I"), c.index());
        Path dir = tmp.resolve("shells-nest");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> oc = Class.forName("net.minecraft.zz.O", true, cl);
            Class<?> ic = Class.forName("net.minecraft.zz.O$I", true, cl);
            assertEquals(oc, ic.getNestHost());
            assertEquals(3, ic.getMethod("read", oc).invoke(null, oc.getConstructor().newInstance()));
        }
    }

    static final String H = "net/minecraft/zz/H";
    static final String S = "net/minecraft/zz/S";

    /** 4차: 손 shim H 에 없는 필드 r 를 읽는 껍데기 S 의 Paper 몸통은 Paper H 의 단순 접근자 getR() 호출로 바뀌어 옮겨진다(손 getR 이 값을 준다). */
    @Test
    void missingHandFieldReadThroughTheTrivialGetter() throws Exception {
        String table = String.join("\n",
                "#furnace-sig-table\t2\tpaper-server-test",
                "C\t33\t" + H + "\tjava/lang/Object\t-\t-\t-",
                "F\t2\t" + H + "\tr\tI\t-",
                "M\t1\t" + H + "\t<init>\t()V\t-",
                "M\t1\t" + H + "\tgetR\t()I\t-",
                "C\t33\t" + S + "\t" + H + "\t-\t-\t-",
                "M\t1\t" + S + "\t<init>\t()V\t-",
                "M\t1\t" + S + "\tuseR\t()I\t-",
                "");
        Path compat = tmp.resolve("compat-h");
        // 손 shim H: 필드 r 없이 getR() 가 7 을 준다(서버 객체에서 읽는 꼴)
        ClassWriter h = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        h.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, H, null, "java/lang/Object", null);
        MethodVisitor mv = h.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = h.visitMethod(Opcodes.ACC_PUBLIC, "getR", "()I", null, null);
        mv.visitCode();
        mv.visitIntInsn(Opcodes.BIPUSH, 7);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        h.visitEnd();
        Path hp = compat.resolve(H + ".class");
        Files.createDirectories(hp.getParent());
        Files.write(hp, h.toByteArray());
        FullShells g = new FullShells(table(table), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();

        // Paper: H 에 필드 r 와 단순 getR, S.useR() = this.r * 2
        ClassWriter ph = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        ph.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, H, null, "java/lang/Object", null);
        ph.visitField(Opcodes.ACC_PROTECTED, "r", "I", null, null).visitEnd();
        mv = ph.visitMethod(Opcodes.ACC_PUBLIC, "getR", "()I", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, H, "r", "I");
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        ph.visitEnd();
        ClassWriter ps = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        ps.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, S, null, H, null);
        mv = ps.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, H, "<init>", "()V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = ps.visitMethod(Opcodes.ACC_PUBLIC, "useR", "()I", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, S, "r", "I");
        mv.visitInsn(Opcodes.ICONST_2);
        mv.visitInsn(Opcodes.IMUL);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        ps.visitEnd();
        Path jar = tmp.resolve("paper-h.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (var e : Map.of(H, ph.toByteArray(), S, ps.toByteArray()).entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey() + ".class"));
                z.write(e.getValue());
                z.closeEntry();
            }
        }
        BodyCopies c = BodyCopies.apply(g, out, jar);
        assertTrue(c.index().contains(S + "#useR()I"), c.index());
        assertEquals(1, c.viaAccessorCount);
        Path dir = tmp.resolve("shells-h");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL(), compat.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> sc = Class.forName("net.minecraft.zz.S", true, cl);
            assertEquals(14, sc.getMethod("useR").invoke(sc.getConstructor().newInstance()));
        }
    }

    private Path paperJar() throws Exception {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, T, null, "java/lang/Object", null);
        for (String f : List.of("A", "C", "Bad", "D")) cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, f, "I", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "M", "Ljava/util/List;", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        mv.visitCode();
        mv.visitInsn(Opcodes.ICONST_5);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, T, "A", "I");
        mv.visitFieldInsn(Opcodes.GETSTATIC, T, "A", "I");
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IADD);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, T, "C", "I");
        mv.visitTypeInsn(Opcodes.NEW, "java/util/ArrayList");
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/ArrayList", "<init>", "()V", false);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, T, "M", "Ljava/util/List;");
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, T, "boom", "()I", false);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, T, "Bad", "I");
        Label two = new Label(), set = new Label();
        mv.visitFieldInsn(Opcodes.GETSTATIC, T, "A", "I");
        mv.visitJumpInsn(Opcodes.IFLE, two);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitJumpInsn(Opcodes.GOTO, set);
        mv.visitLabel(two);
        mv.visitInsn(Opcodes.ICONST_2);
        mv.visitLabel(set);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, T, "D", "I");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "boom", "()I", null, null);
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalStateException");
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalStateException", "<init>", "()V", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        for (String[] m : new String[][] {{"get", "C"}, {"readD", "D"}}) {
            mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, m[0], "()I", null, null);
            mv.visitCode();
            mv.visitFieldInsn(Opcodes.GETSTATIC, T, m[1], "I");
            mv.visitInsn(Opcodes.IRETURN);
            mv.visitMaxs(0, 0);
            mv.visitEnd();
        }
        cw.visitEnd();
        // 다른 클래스 U 가 M 을 건드린다 → 서버 쪽이 채우는 모음일 수 있어 옮기지 않는다
        ClassWriter u = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        u.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, "net/minecraft/zz/U", null, "java/lang/Object", null);
        mv = u.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "touch", "()V", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, T, "M", "Ljava/util/List;");
        mv.visitLdcInsn("x");
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "add", "(Ljava/lang/Object;)Z", true);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        u.visitEnd();
        return jar("paper.jar", Map.of(T, cw.toByteArray(), "net/minecraft/zz/U", u.toByteArray()));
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

    static final String G = "net/minecraft/zz/G";

    /**
     * 5차: 클래스 초기화만 채우는 바뀌는 모음. L = new ArrayList(), X = reg("a"), Y = reg("b") (reg 는 L 에 더하고 돌려줌), count() = L.size().
     * L 에 닿는 것은 G 뿐이고 reg 는 G 초기화에서만 불리니 L·X·Y·reg·count 를 모두 옮기고, 실행하면 Paper 처럼 L = [a, b].
     */
    @Test
    void collectionFilledOnlyByItsStaticInitializer() throws Exception {
        String table = String.join("\n",
                "#furnace-sig-table\t2\tpaper-server-test",
                "C\t33\t" + G + "\tjava/lang/Object\t-\t-\t-",
                "F\t9\t" + G + "\tL\tLjava/util/List;\t-",
                "F\t9\t" + G + "\tX\tLjava/lang/String;\t-",
                "F\t9\t" + G + "\tY\tLjava/lang/String;\t-",
                "M\t10\t" + G + "\treg\t(Ljava/lang/String;)Ljava/lang/String;\t-",
                "M\t9\t" + G + "\tcount\t()I\t-",
                "F\t9\t" + G + "\tZ\tI\t-",
                "M\t9\t" + G + "\treadZ\t()I\t-",
                "F\t9\t" + G + "\tW\tI\t-",
                "M\t9\t" + G + "\tbump\t()I\t-",
                "M\t9\t" + G + "\tagain\t()I\t-",
                "");
        Path compat = tmp.resolve("compat-g");
        Files.createDirectories(compat);
        FullShells g = new FullShells(table(table), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, G, null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "L", "Ljava/util/List;", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "X", "Ljava/lang/String;", null, null).visitEnd();
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "Y", "Ljava/lang/String;", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, "java/util/ArrayList");
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/ArrayList", "<init>", "()V", false);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, G, "L", "Ljava/util/List;");
        for (String[] f : new String[][] {{"X", "a"}, {"Y", "b"}}) {
            mv.visitLdcInsn(f[1]);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, G, "reg", "(Ljava/lang/String;)Ljava/lang/String;", false);
            mv.visitFieldInsn(Opcodes.PUTSTATIC, G, f[0], "Ljava/lang/String;");
        }
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, "reg", "(Ljava/lang/String;)Ljava/lang/String;", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, G, "L", "Ljava/util/List;");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "add", "(Ljava/lang/Object;)Z", true);
        mv.visitInsn(Opcodes.POP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "count", "()I", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, G, "L", "Ljava/util/List;");
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "size", "()I", true);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        // Z: Paper 어디서도 넣지 않는 정적 필드 — 값은 늘 0 이라 껍데기 기본값과 같아 읽는 readZ 도 옮긴다
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "Z", "I", null, null).visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "readZ", "()I", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, G, "Z", "I");
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        // W: 초기화는 넣지 않고 메서드(bump)만 바꾸는 정적 상태(StrongholdPieces.totalWeight 꼴) — 처음 값은 늘 0 이라 껍데기 기본값과 같아 bump 도 옮긴다
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "W", "I", null, null).visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "bump", "()I", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, G, "W", "I");
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IADD);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, G, "W", "I");
        mv.visitFieldInsn(Opcodes.GETSTATIC, G, "W", "I");
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        // again: Paper 안의 다른 메서드가 bump 를 부른다 — 바꾸는 쪽이 Paper 코드라 껍데기에서도 같은 차례로 세워진다
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "again", "()I", null, null);
        mv.visitCode();
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, G, "bump", "()I", false);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        BodyCopies c = BodyCopies.apply(g, out, jar("paper-g.jar", Map.of(G, cw.toByteArray())));
        assertTrue(c.index().contains(G + "#readZ()I"), c.index());
        assertTrue(c.index().contains(G + "#bump()I"), c.index());
        assertEquals(1, c.mutableGroups, c.index());
        assertEquals(3, c.copiedStatics, c.index());
        Path dir = tmp.resolve("shells-g");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> gc = Class.forName("net.minecraft.zz.G", true, cl);
            assertEquals(List.of("a", "b"), gc.getField("L").get(null));
            assertEquals("b", gc.getField("Y").get(null));
            assertEquals(2, gc.getMethod("count").invoke(null));
            assertEquals(0, gc.getMethod("readZ").invoke(null));
            assertEquals(1, gc.getMethod("again").invoke(null));
            assertEquals(2, gc.getMethod("bump").invoke(null));
        }
    }

    /**
     * 필드에 넣지 않고 쓰는 쪽(private static void reg)만 부르는 초기화 문장도 모음 묶음으로 옮긴다(남은 shim 자동화 3단계, 12-06):
     * M = new HashMap(); reg("a", "x"); reg("b", "y") — reg 는 M.put(k, new String(v))(F 보다 위 칸의 new;dup 은 F 를 건드리지 않는다).
     */
    @Test
    void writerCallStatementsJoinTheCollectionGroup() throws Exception {
        String h = "net/minecraft/zz/H";
        String table = String.join("\n",
                "#furnace-sig-table\t2\tpaper-server-test",
                "C\t33\t" + h + "\tjava/lang/Object\t-\t-\t-",
                "F\t9\t" + h + "\tM\tLjava/util/Map;\t-",
                "M\t10\t" + h + "\treg\t(Ljava/lang/String;Ljava/lang/String;)V\t-",
                "M\t9\t" + h + "\tsize\t()I\t-",
                "");
        Path compat = tmp.resolve("compat-h");
        Files.createDirectories(compat);
        FullShells g = new FullShells(table(table), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, h, null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "M", "Ljava/util/Map;", null, null).visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null);
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, "java/util/HashMap");
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/util/HashMap", "<init>", "()V", false);
        mv.visitFieldInsn(Opcodes.PUTSTATIC, h, "M", "Ljava/util/Map;");
        for (String[] kv : new String[][] {{"a", "x"}, {"b", "y"}}) {
            mv.visitLdcInsn(kv[0]);
            mv.visitLdcInsn(kv[1]);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, h, "reg", "(Ljava/lang/String;Ljava/lang/String;)V", false);
        }
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC, "reg", "(Ljava/lang/String;Ljava/lang/String;)V", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, h, "M", "Ljava/util/Map;");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/String");
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/String", "<init>", "(Ljava/lang/String;)V", false);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", true);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "size", "()I", null, null);
        mv.visitCode();
        mv.visitFieldInsn(Opcodes.GETSTATIC, h, "M", "Ljava/util/Map;");
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "size", "()I", true);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
        cw.visitEnd();
        BodyCopies c = BodyCopies.apply(g, out, jar("paper-h.jar", Map.of(h, cw.toByteArray())));
        assertEquals(1, c.mutableGroups, c.index());
        assertTrue(c.index().contains(h + "#size()I"), c.index());
        Path dir = tmp.resolve("shells-h");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> hc = Class.forName("net.minecraft.zz.H", true, cl);
            assertEquals(Map.of("a", "x", "b", "y"), hc.getField("M").get(null));
            assertEquals(2, hc.getMethod("size").invoke(null));
        }
    }

    static SigTable table(String text) throws Exception {
        return SigTable.read(new BufferedReader(new StringReader(text)));
    }
}
