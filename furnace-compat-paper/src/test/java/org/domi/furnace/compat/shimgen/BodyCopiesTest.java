package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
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
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.tools.extract.SigTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;

/**
 * 몸통 복사(12-05 완화): 작은 가짜 서명표로 껍데기를 만들고, ASM 으로 만든 가짜 "Paper jar" 의 몸통을 옮긴 뒤 실제 JVM 에 올려 본다.
 * 값 클래스 V(생성자·필드·같은 클래스 호출·람다)는 옮겨져 바닐라처럼 돌고, 값 없는 정적 필드를 읽는 메서드와 거기 기대는 메서드는 던지는 몸통으로 남는다.
 * 손 shim 감싸개(ShimCtor)가 상속하는 클래스의 인스턴스 필드도 옮기지 않는다.
 */
class BodyCopiesTest {

    @TempDir
    Path tmp;

    static final String V = "net/minecraft/zz/V";
    static final String B = "net/minecraft/zz/Base";
    static final String W = "net/minecraft/zz/Wrap";
    static final String SHIM_CTOR = "Lorg/domi/furnace/compat/nms/ShimCtor;";

    static final String PAPER = String.join("\n",
            "#furnace-sig-table\t2\tpaper-server-test",
            "C\t33\t" + V + "\tjava/lang/Object\t-\t-\t-",
            "F\t18\t" + V + "\tx\tI\t-",
            "F\t9\t" + V + "\tS\tI\t-",
            "M\t1\t" + V + "\t<init>\t(I)V\t-",
            "M\t1\t" + V + "\ttwice\t()I\t-",
            "M\t1\t" + V + "\tplus\t(L" + V + ";)L" + V + ";\t-",
            "M\t1\t" + V + "\tviaLambda\t()I\t-",
            "M\t4106\t" + V + "\tlambda$viaLambda$0\t(L" + V + ";)I\t-",
            "M\t1\t" + V + "\tbad\t()I\t-",
            "M\t1\t" + V + "\tworse\t()I\t-",
            "C\t33\t" + B + "\tjava/lang/Object\t-\t-\t-",
            "F\t2\t" + B + "\tf\tI\t-",
            "M\t1\t" + B + "\t<init>\t()V\t-",
            "M\t1\t" + B + "\treadF\t()I\t-",
            "M\t1\t" + B + "\tcallsHand\t()I\t-",
            "C\t33\t" + W + "\t" + B + "\t-\t-\t-",
            "M\t1\t" + W + "\tlive\t()I\t-",
            "");

    @Test
    void copiesWhatOnlyNeedsLiveMembersAndLeavesTheRestThrowing() throws Exception {
        Path compat = tmp.resolve("compat");
        // 손 shim 감싸개: Wrap extends Base(껍데기), ShimCtor 생성자로만 만든다
        write(compat, W, B, cw -> {
            MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(" + SHIM_CTOR + ")V", null, null);
            mv.visitCode();
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitMethodInsn(Opcodes.INVOKESPECIAL, B, "<init>", "()V", false);   // 전체 껍데기에는 ShimCtor 생성자가 없다(명세 생성물만) — 복사한 기본 생성자
            mv.visitInsn(Opcodes.RETURN);
            mv.visitMaxs(1, 2);
            mv.visitEnd();
            ret(cw, "live", 77);
        });
        Path jar = paperJar();
        FullShells g = new FullShells(table(PAPER), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(compat)));
        Map<String, byte[]> out = g.generate();
        int shellBefore = g.shellMembers;
        BodyCopies c = BodyCopies.apply(g, out, jar);

        assertEquals(List.of("<init>", "callsHand"), c.copied.get(B).stream().map(BodyCopies.Key::name).sorted().toList(),
                "readF 는 감싸개가 상속하는 클래스의 인스턴스 필드라 안 옮긴다");
        List<String> vs = c.copied.get(V).stream().map(BodyCopies.Key::name).sorted().toList();
        assertEquals(List.of("<init>", "lambda$viaLambda$0", "plus", "twice", "viaLambda"), vs);
        assertEquals(6, c.copiedShells, "V 넷 + Base 둘");
        assertEquals(1, c.copiedLambdas);
        assertEquals(shellBefore - 6, g.shellMembers);

        Path dir = tmp.resolve("shells");
        for (var e : out.entrySet()) {
            Path p = dir.resolve(e.getKey() + ".class");
            Files.createDirectories(p.getParent());
            Files.write(p, e.getValue());
        }
        try (URLClassLoader cl = new URLClassLoader(new URL[]{dir.toUri().toURL(), compat.toUri().toURL()}, getClass().getClassLoader())) {
            Class<?> v = Class.forName("net.minecraft.zz.V", true, cl);
            Object three = v.getConstructor(int.class).newInstance(3);
            assertEquals(6, v.getMethod("twice").invoke(three));
            Object five = v.getMethod("plus", v).invoke(three, v.getConstructor(int.class).newInstance(2));
            assertEquals(10, v.getMethod("twice").invoke(five));
            assertEquals(4, v.getMethod("viaLambda").invoke(three), "람다 몸통도 옮겨진다(lambda$copy$ 이름)");
            assertTrue(java.util.Arrays.stream(v.getDeclaredMethods()).anyMatch(m -> m.getName().equals("lambda$copy$viaLambda$0")));
            // 값 없는 정적 필드를 읽는 bad 와 그것을 부르는 worse 는 그대로 던진다
            for (String m : List.of("bad", "worse")) {
                InvocationTargetException ite = assertThrows(InvocationTargetException.class, () -> v.getMethod(m).invoke(three), m);
                assertInstanceOf(UnsupportedNmsCall.class, ite.getCause(), m);
            }
            Class<?> w = Class.forName("net.minecraft.zz.Wrap", true, cl);
            Object wrap = w.getConstructor(Class.forName("org.domi.furnace.compat.nms.ShimCtor", true, cl))
                    .newInstance(org.domi.furnace.compat.nms.ShimCtor.TAG);
            assertEquals(78, w.getMethod("callsHand").invoke(wrap), "상위 껍데기의 복사 몸통이 손 메서드를 부른다");
            InvocationTargetException ite = assertThrows(InvocationTargetException.class, () -> w.getMethod("readF").invoke(wrap));
            assertInstanceOf(UnsupportedNmsCall.class, ite.getCause());
        }
    }

    @Test
    void offWithoutTheJar() throws Exception {
        FullShells g = new FullShells(table(PAPER), table(EMPTY), table(EMPTY), new FullShells.Existing(List.of(tmp.resolve("none"))));
        String before = System.getProperty(BodyCopies.PAPER_JAR_PROP);
        System.clearProperty(BodyCopies.PAPER_JAR_PROP);
        try {
            assertEquals(null, BodyCopies.apply(g, g.generate()));
            System.setProperty(BodyCopies.PAPER_JAR_PROP, tmp.resolve("missing.jar").toString());
            assertThrows(IllegalStateException.class, () -> BodyCopies.apply(g, g.generate()));
        } finally {
            if (before == null) System.clearProperty(BodyCopies.PAPER_JAR_PROP);
            else System.setProperty(BodyCopies.PAPER_JAR_PROP, before);
        }
        assertFalse(Files.exists(tmp.resolve("missing.jar")));
    }

    static final String EMPTY = "#furnace-sig-table\t2\tempty\n";

    /** 가짜 Paper jar: 표의 멤버마다 진짜 몸통. */
    private Path paperJar() throws Exception {
        Path jar = tmp.resolve("paper.jar");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(jar))) {
            put(z, V, cls(V, "java/lang/Object", cw -> {
                cw.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "x", "I", null, null).visitEnd();
                cw.visitField(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "S", "I", null, null).visitEnd();
                MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "(I)V", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitVarInsn(Opcodes.ILOAD, 1);
                mv.visitFieldInsn(Opcodes.PUTFIELD, V, "x", "I");
                mv.visitInsn(Opcodes.RETURN);
                mv.visitMaxs(2, 2);
                mv.visitEnd();
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "twice", "()I", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitFieldInsn(Opcodes.GETFIELD, V, "x", "I");
                mv.visitInsn(Opcodes.ICONST_2);
                mv.visitInsn(Opcodes.IMUL);
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(2, 1);
                mv.visitEnd();
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "plus", "(L" + V + ";)L" + V + ";", null, null);
                mv.visitCode();
                mv.visitTypeInsn(Opcodes.NEW, V);
                mv.visitInsn(Opcodes.DUP);
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitFieldInsn(Opcodes.GETFIELD, V, "x", "I");
                mv.visitVarInsn(Opcodes.ALOAD, 1);
                mv.visitFieldInsn(Opcodes.GETFIELD, V, "x", "I");
                mv.visitInsn(Opcodes.IADD);
                mv.visitMethodInsn(Opcodes.INVOKESPECIAL, V, "<init>", "(I)V", false);
                mv.visitInsn(Opcodes.ARETURN);
                mv.visitMaxs(4, 2);
                mv.visitEnd();
                // viaLambda: ((ToIntFunction<V>) V::lambda).applyAsInt(this) — 람다 몸통은 x + 1
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "viaLambda", "()I", null, null);
                mv.visitCode();
                Handle meta = new Handle(Opcodes.H_INVOKESTATIC, "java/lang/invoke/LambdaMetafactory", "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;", false);
                mv.visitInvokeDynamicInsn("applyAsInt", "()Ljava/util/function/ToIntFunction;", meta,
                        Type.getType("(Ljava/lang/Object;)I"), new Handle(Opcodes.H_INVOKESTATIC, V, "lambda$viaLambda$0", "(L" + V + ";)I", false),
                        Type.getType("(L" + V + ";)I"));
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/function/ToIntFunction", "applyAsInt", "(Ljava/lang/Object;)I", true);
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(2, 1);
                mv.visitEnd();
                mv = cw.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_STATIC | Opcodes.ACC_SYNTHETIC, "lambda$viaLambda$0", "(L" + V + ";)I", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitFieldInsn(Opcodes.GETFIELD, V, "x", "I");
                mv.visitInsn(Opcodes.ICONST_1);
                mv.visitInsn(Opcodes.IADD);
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(2, 1);
                mv.visitEnd();
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "bad", "()I", null, null);
                mv.visitCode();
                mv.visitFieldInsn(Opcodes.GETSTATIC, V, "S", "I");
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(1, 1);
                mv.visitEnd();
                // S 는 Paper 에서 다른 곳(서버 기동 같은)이 넣는다 → 초기값이 Paper 값이 아니라 껍데기 값 없음
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, "setS", "()V", null, null);
                mv.visitCode();
                mv.visitInsn(Opcodes.ICONST_1);
                mv.visitFieldInsn(Opcodes.PUTSTATIC, V, "S", "I");
                mv.visitInsn(Opcodes.RETURN);
                mv.visitMaxs(1, 0);
                mv.visitEnd();
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "worse", "()I", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, V, "bad", "()I", false);
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(1, 1);
                mv.visitEnd();
            }));
            put(z, B, cls(B, "java/lang/Object", cw -> {
                cw.visitField(Opcodes.ACC_PRIVATE, "f", "I", null, null).visitEnd();
                MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
                mv.visitInsn(Opcodes.RETURN);
                mv.visitMaxs(1, 1);
                mv.visitEnd();
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "readF", "()I", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitFieldInsn(Opcodes.GETFIELD, B, "f", "I");
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(1, 1);
                mv.visitEnd();
                // callsHand: ((Wrap) this).live() + 1 — Paper 에선 하위가 덮는 메서드를 부르는 꼴(여기선 손 shim 메서드)
                mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "callsHand", "()I", null, null);
                mv.visitCode();
                mv.visitVarInsn(Opcodes.ALOAD, 0);
                mv.visitTypeInsn(Opcodes.CHECKCAST, W);
                mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, W, "live", "()I", false);
                mv.visitInsn(Opcodes.ICONST_1);
                mv.visitInsn(Opcodes.IADD);
                mv.visitInsn(Opcodes.IRETURN);
                mv.visitMaxs(2, 1);
                mv.visitEnd();
            }));
        }
        return jar;
    }

    private static byte[] cls(String name, String sup, Consumer<ClassWriter> body) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, name, null, sup, null);
        body.accept(cw);
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static void put(ZipOutputStream z, String name, byte[] b) throws Exception {
        z.putNextEntry(new ZipEntry(name + ".class"));
        z.write(b);
        z.closeEntry();
    }

    private static void write(Path dir, String name, String sup, Consumer<ClassWriter> body) throws Exception {
        Path p = dir.resolve(name + ".class");
        Files.createDirectories(p.getParent());
        Files.write(p, cls(name, sup, body));
    }

    private static void ret(ClassWriter cw, String name, int value) {
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, name, "()I", null, null);
        mv.visitCode();
        mv.visitIntInsn(Opcodes.BIPUSH, value);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(1, 1);
        mv.visitEnd();
    }

    static SigTable table(String text) throws Exception {
        return SigTable.read(new BufferedReader(new StringReader(text)));
    }
}
