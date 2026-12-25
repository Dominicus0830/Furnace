package org.domi.furnace.compat.nms;

import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.Handle;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 옛 플러그인이 컴파일한 {@code org.bukkit.util.Consumer} 서술자의 API 호출(예: {@code World#spawn(Location, Class, Consumer)})을
 * {@code java.util.function.Consumer} 로 바꾼다(Paper {@code Commodore} 와 같은 규칙: 소유자가 {@code org/bukkit} 로 시작할 때).
 * 옛 형은 새 형을 상속하므로 넘기는 객체는 그대로다.
 */
final class OldConsumer extends ClassVisitor {

    static final String OLD = "org/bukkit/util/Consumer";
    private static final String NEW = "java/util/function/Consumer";

    private final boolean[] changed;

    OldConsumer(ClassVisitor next, boolean[] changed) {
        super(Opcodes.ASM9, next);
        this.changed = changed;
    }

    private String fix(String owner, String desc) {
        if (!owner.startsWith("org/bukkit") || !desc.contains(OLD)) return desc;
        changed[1] = true;
        return desc.replace(OLD, NEW);
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
        if (mv == null) return null;
        return new MethodVisitor(Opcodes.ASM9, mv) {
            @Override
            public void visitMethodInsn(int opcode, String owner, String mname, String desc, boolean itf) {
                super.visitMethodInsn(opcode, owner, mname, fix(owner, desc), itf);
            }

            @Override
            public void visitInvokeDynamicInsn(String mname, String desc, Handle bsm, Object... args) {
                Object[] out = args.clone();
                for (int i = 0; i < out.length; i++) {
                    if (out[i] instanceof Handle h && h.getTag() >= Opcodes.H_INVOKEVIRTUAL) {
                        out[i] = new Handle(h.getTag(), h.getOwner(), h.getName(), fix(h.getOwner(), h.getDesc()), h.isInterface());
                    }
                }
                super.visitInvokeDynamicInsn(mname, desc, bsm, out);
            }
        };
    }
}
