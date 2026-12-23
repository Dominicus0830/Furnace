package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/** 옮겨 온 몸통이 부르는 Paper 내부 인터페이스만 상속 목록에 되돌린다. */
class InternalInterfacesTest {

    private static final String USED = "ca/spottedleaf/x/Used", CAST = "ca/spottedleaf/x/Cast", IDLE = "ca/spottedleaf/x/Idle", GONE = "ca/spottedleaf/x/Gone";

    private static byte[] type(String name, int access, String sig, String superName, String... itfs) {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V21, access, name, sig, superName, itfs);
        cw.visitEnd();
        return cw.toByteArray();
    }

    private static byte[] itf(String name) { return type(name, Opcodes.ACC_PUBLIC | Opcodes.ACC_INTERFACE | Opcodes.ACC_ABSTRACT, null, "java/lang/Object"); }

    private static byte[] caller() {
        ClassWriter cw = new ClassWriter(0);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "a/Caller", null, "java/lang/Object", null);
        var mv = cw.visitMethod(Opcodes.ACC_STATIC, "m", "(Ljava/lang/Object;)V", null, null);
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, USED, "go", "()V", true);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitTypeInsn(Opcodes.CHECKCAST, CAST);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, GONE, "go", "()V", true);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(1, 1);
        mv.visitEnd();
        cw.visitEnd();
        return cw.toByteArray();
    }

    @Test
    void onlyInterfacesTheCodeUsesComeBack() {
        Map<String, byte[]> classes = new HashMap<>();
        classes.put("a/Caller", caller());
        classes.put(USED, itf(USED));
        classes.put(IDLE, itf(IDLE));
        classes.put("a/Base", type("a/Base", Opcodes.ACC_PUBLIC, "<T:Ljava/lang/Object;>Ljava/lang/Object;Ljava/lang/Comparable<TT;>;", "java/lang/Object", "java/lang/Comparable"));
        classes.put("a/Sub", type("a/Sub", Opcodes.ACC_PUBLIC, null, "a/Base"));
        classes.put("a/Has", type("a/Has", Opcodes.ACC_PUBLIC, null, "java/lang/Object", USED));
        Map<String, List<String>> paper = Map.of("a/Base", List.of("java/lang/Comparable", USED, IDLE, CAST, GONE), "a/Sub", List.of(USED), "a/Has", List.of(USED), "a/Caller", List.of());
        Map<String, byte[]> other = Map.of(CAST, itf(CAST));   // 손으로 쓴 인터페이스

        var restored = InternalInterfaces.apply(classes, other::get, paper::get);

        assertEquals(Map.of("a/Base", List.of(USED, CAST)), restored);
        assertEquals(List.of("java/lang/Comparable", USED, CAST), List.of(new ClassReader(classes.get("a/Base")).getInterfaces()));
        String[] sig = {null};
        new ClassReader(classes.get("a/Base")).accept(new org.objectweb.asm.ClassVisitor(Opcodes.ASM9) {
            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) { sig[0] = signature; }
        }, 0);
        assertEquals("<T:Ljava/lang/Object;>Ljava/lang/Object;Ljava/lang/Comparable<TT;>;L" + USED + ";L" + CAST + ";", sig[0]);
        assertEquals(0, new ClassReader(classes.get("a/Sub")).getInterfaces().length);   // 상위가 이미 구현한다
        assertEquals(1, new ClassReader(classes.get("a/Has")).getInterfaces().length);
    }
}
