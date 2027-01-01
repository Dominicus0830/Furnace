package org.domi.furnace.compat.nms;

import java.util.HashSet;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * Mojang 이름으로 바꾸면 플러그인 자기 메서드가 NMS 메서드를 우연히 덮는 경우(점수판 라이브러리의 {@code getName() { return b(); }} 꼴).
 * Spigot 서버에서는 {@code b()}(NMS getName)와 플러그인 {@code getName()} 이 다른 메서드지만 이름을 바꾸면 하나가 되어 자기를 끝없이 부른다.
 * 그래서 그 클래스 안에서 자기 소유로 부른 NMS 메서드는 상위 클래스 몸통({@code super.getName()})으로 보낸다. 서버가 부르는 쪽은 플러그인
 * 메서드를 거치고, 그 메서드는 NMS 값을 돌려받는다. 이름 바꾸기({@link SpigotRemapper}) 앞에서 원래 이름을 보고 건다.
 */
final class SpigotShadowedSupers extends ClassVisitor {

    private final SpigotRemapper spigot;
    /** 이 클래스가 선언한 메서드(원래 "이름 서술자"). */
    private final Set<String> declared = new HashSet<>();
    private String self;
    private String superName;

    private SpigotShadowedSupers(ClassVisitor next, SpigotRemapper spigot) {
        super(Opcodes.ASM9, next);
        this.spigot = spigot;
    }

    /** NMS 를 상속할 수 있는 클래스(상위가 있는)에만 건다. 그 밖에는 {@code next} 그대로. */
    static ClassVisitor wrap(ClassReader reader, ClassVisitor next, SpigotRemapper spigot) {
        String sup = reader.getSuperName();
        if (spigot == null || sup == null || sup.startsWith("java/") || (reader.getAccess() & Opcodes.ACC_INTERFACE) != 0) return next;
        SpigotShadowedSupers v = new SpigotShadowedSupers(next, spigot);
        v.self = reader.getClassName();
        v.superName = sup;
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                if ((access & (Opcodes.ACC_STATIC | Opcodes.ACC_PRIVATE)) == 0) v.declared.add(name + ' ' + descriptor);
                return null;
            }
        }, ClassReader.SKIP_CODE);
        return v;
    }

    @Override
    public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
        MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
        if (mv == null) return null;
        return new MethodVisitor(Opcodes.ASM9, mv) {
            @Override
            public void visitMethodInsn(int opcode, String owner, String called, String desc, boolean itf) {
                if (opcode == Opcodes.INVOKEVIRTUAL && owner.equals(self)) {
                    String mapped = spigot.mapMethodName(owner, called, desc);
                    if (!mapped.equals(called) && declared.contains(mapped + ' ' + desc)) {
                        super.visitMethodInsn(Opcodes.INVOKESPECIAL, superName, called, desc, false);
                        return;
                    }
                }
                super.visitMethodInsn(opcode, owner, called, desc, itf);
            }
        };
    }
}
