// 자바 에이전트: 바닐라 ChunkGenerator.applyBiomeDecoration 이 불릴 때마다 차원과 청크를 deco.txt 에 적는다(README.md).
import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

public class DecoAgent {
    private static final String TARGET = "net/minecraft/world/level/chunk/ChunkGenerator";

    public static void premain(String args, Instrumentation instrumentation) {
        instrumentation.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String name, Class<?> type, ProtectionDomain domain, byte[] bytes) {
                return TARGET.equals(name) ? patch(bytes) : null;
            }
        });
    }

    private static byte[] patch(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String method, String desc, String signature, String[] exceptions) {
                MethodVisitor next = super.visitMethod(access, method, desc, signature, exceptions);
                if (!method.equals("applyBiomeDecoration")) return next;
                return new MethodVisitor(Opcodes.ASM9, next) {
                    @Override
                    public void visitCode() {
                        super.visitCode();
                        visitVarInsn(Opcodes.ALOAD, 1);   // WorldGenLevel
                        visitVarInsn(Opcodes.ALOAD, 2);   // ChunkAccess
                        visitMethodInsn(Opcodes.INVOKESTATIC, "DecoLog", "log", "(Ljava/lang/Object;Ljava/lang/Object;)V", false);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }
}
