package org.domi.oracle;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 정답기용 자바 에이전트. Paper 개발 번들(1.21.4 부터, 디컴파일해 다시 컴파일한 것)은 난수의 nextDouble 이 double 상수(2^-53)를
 * float 로 곱해 바닐라와 잡음 값이 어긋난다. 두 난수 클래스의 nextDouble 을 바닐라 식으로 되돌린다.
 */
public final class VanillaDoubles implements ClassFileTransformer {

    private static final float FLOAT_UNIT = 1.110223E-16f;
    private static final double DOUBLE_UNIT = 1.1102230246251565E-16;

    public static void premain(String args, Instrumentation instrumentation) {
        instrumentation.addTransformer(new VanillaDoubles());
    }

    @Override
    public byte[] transform(ClassLoader loader, String name, Class<?> redefined, ProtectionDomain domain, byte[] bytes) {
        if (!"net/minecraft/world/level/levelgen/XoroshiroRandomSource".equals(name)
                && !"net/minecraft/world/level/levelgen/BitRandomSource".equals(name)) return null;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        new ClassReader(bytes).accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String descriptor, String signature, String[] exceptions) {
                MethodVisitor out = super.visitMethod(access, method, descriptor, signature, exceptions);
                if (!method.equals("nextDouble") || !descriptor.equals("()D")) return out;
                return new MethodVisitor(Opcodes.ASM9, out) {
                    @Override public void visitInsn(int opcode) {
                        if (opcode == Opcodes.F2D) return;
                        super.visitInsn(opcode == Opcodes.L2F ? Opcodes.L2D : opcode == Opcodes.FMUL ? Opcodes.DMUL : opcode);
                    }
                    @Override public void visitLdcInsn(Object value) {
                        super.visitLdcInsn(value instanceof Float f && f == FLOAT_UNIT ? (Object) DOUBLE_UNIT : value);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }
}
