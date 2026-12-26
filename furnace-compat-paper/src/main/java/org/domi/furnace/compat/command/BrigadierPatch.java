package org.domi.furnace.compat.command;

import java.util.function.UnaryOperator;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.FieldVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Paper 가 Brigadier {@code CommandNode} 에 더한 {@code removeCommand(String)} 와 {@code clientNode} 필드를 Mojang 원본 클래스에 넣고,
 * {@code requirement} 필드를 Paper 처럼 public 이며 바꿀 수 있게 연다(DreamDisplays 가 명령 조건을 이 필드에 바로 쓴다).
 * 플러그인(cloud 등)은 이 메서드를 reflection 이나 직접 호출로 써서 명령을 내린다. 서버 라이브러리 로더가 그 클래스를 정의할 때 부른다.
 */
public final class BrigadierPatch implements UnaryOperator<byte[]> {

    private static final String NAME = "removeCommand";
    private static final String DESC = "(Ljava/lang/String;)V";

    @Override
    public byte[] apply(byte[] original) {
        ClassReader reader = new ClassReader(original);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            private String owner;
            private boolean present;
            private boolean hasClientNode;

            @Override
            public void visit(int version, int access, String name, String signature, String superName, String[] interfaces) {
                owner = name;
                super.visit(version, access, name, signature, superName, interfaces);
            }

            @Override
            public FieldVisitor visitField(int access, String name, String desc, String signature, Object value) {
                hasClientNode |= "clientNode".equals(name);
                if ("requirement".equals(name)) access = access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL) | Opcodes.ACC_PUBLIC;
                return super.visitField(access, name, desc, signature, value);
            }

            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                present |= NAME.equals(name) && DESC.equals(desc);
                return super.visitMethod(access, name, desc, signature, exceptions);
            }

            @Override
            public void visitEnd() {
                if (!hasClientNode) super.visitField(Opcodes.ACC_PUBLIC, "clientNode", "Lcom/mojang/brigadier/tree/LiteralCommandNode;", null, null).visitEnd();
                if (!present) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC, NAME, DESC, null, null);
                    m.visitCode();
                    for (String map : new String[] {"children", "literals", "arguments"}) {
                        m.visitVarInsn(Opcodes.ALOAD, 0);
                        m.visitFieldInsn(Opcodes.GETFIELD, owner, map, "Ljava/util/Map;");
                        m.visitVarInsn(Opcodes.ALOAD, 1);
                        m.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/Map", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;", true);
                        m.visitInsn(Opcodes.POP);
                    }
                    m.visitInsn(Opcodes.RETURN);
                    m.visitMaxs(2, 2);
                    m.visitEnd();
                }
                super.visitEnd();
            }
        }, 0);
        return writer.toByteArray();
    }
}
