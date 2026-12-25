package org.domi.furnace.compat.log;

import java.util.function.UnaryOperator;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Paper 가 Mojang {@code LogUtils} 에 더한 {@code getClassLogger()} 를 원본 클래스에 넣는다. {@code getLogger()} 와 달리 부른 클래스의 짧은 이름으로 기록한다.
 * 서버 라이브러리 로더가 그 클래스를 정의할 때 부른다.
 */
public final class LogUtilsPatch implements UnaryOperator<byte[]> {

    private static final String NAME = "getClassLogger";
    private static final String DESC = "()Lorg/slf4j/Logger;";
    private static final String WALKER = "STACK_WALKER";

    @Override
    public byte[] apply(byte[] original) {
        ClassReader reader = new ClassReader(original);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            private String owner;
            private boolean present;
            private boolean hasWalker;

            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                owner = name;
                super.visit(version, access, name, signature, superName, interfaces);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                hasWalker |= WALKER.equals(name);
                return super.visitField(access, name, desc, signature, value);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                present |= NAME.equals(name) && DESC.equals(desc);
                return super.visitMethod(access, name, desc, signature, exceptions);
            }

            @Override
            public void visitEnd() {
                if (!present && hasWalker) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, NAME, DESC, null, null);
                    m.visitCode();
                    m.visitFieldInsn(Opcodes.GETSTATIC, owner, WALKER, "Ljava/lang/StackWalker;");
                    m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StackWalker", "getCallerClass", "()Ljava/lang/Class;", false);
                    m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "getSimpleName", "()Ljava/lang/String;", false);
                    m.visitMethodInsn(Opcodes.INVOKESTATIC, "org/slf4j/LoggerFactory", "getLogger", "(Ljava/lang/String;)Lorg/slf4j/Logger;", false);
                    m.visitInsn(Opcodes.ARETURN);
                    m.visitMaxs(1, 0);
                    m.visitEnd();
                }
                super.visitEnd();
            }
        }, 0);
        return writer.toByteArray();
    }
}
