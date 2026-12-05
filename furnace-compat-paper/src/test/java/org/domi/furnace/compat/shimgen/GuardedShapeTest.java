package org.domi.furnace.compat.shimgen;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 가드 연결 몸통의 모양을 가짜 몸통 하나로 직접 본다: 묶였으면(Peers.isBound) 연결 쪽(42), 아니면 채운 자기 몸통(7)을 돌려주고 인자도 그대로 넘어가는가.
 * 실제 껍데기에는 지금 채운 몸통이 있는 가드 줄이 없어(영역 3) 생성 결과로는 이 길이 닿지 않으므로 이 시험이 길을 지킨다.
 */
class GuardedShapeTest {

    static final String OWNER = "org/domi/furnace/compat/shimgen/GuardedFake";

    static class Loader extends ClassLoader {
        Loader() { super(GuardedShapeTest.class.getClassLoader()); }

        Class<?> defineAny(String n, byte[] b) { return defineClass(n, b, 0, b.length); }

        Class<?> define(byte[] b) { return defineClass(OWNER.replace('/', '.'), b, 0, b.length); }
    }

    /** read(I)I: 묶였으면 42+a, 아니면 furnace$own$read(a) = a+7. */
    static byte[] fake() {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        cw.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, OWNER, null, "java/lang/Object", null);
        cw.visitField(Opcodes.ACC_PROTECTED | Opcodes.ACC_FINAL, "mob", "Lnet/minecraft/world/entity/Mob;", null, null).visitEnd();
        MethodVisitor own = cw.visitMethod(Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNTHETIC, "furnace$own$read", "(I)I", null, null);
        own.visitCode();
        own.visitVarInsn(Opcodes.ILOAD, 1);
        own.visitIntInsn(Opcodes.BIPUSH, 7);
        own.visitInsn(Opcodes.IADD);
        own.visitInsn(Opcodes.IRETURN);
        own.visitMaxs(0, 0);
        own.visitEnd();
        MethodVisitor mv = cw.visitMethod(Opcodes.ACC_PUBLIC, "read", "(I)I", null, null);
        FullShells.guardedShape(mv, OWNER, "read", "(I)I", v -> {
            v.visitVarInsn(Opcodes.ILOAD, 1);
            v.visitIntInsn(Opcodes.BIPUSH, 42);
            v.visitInsn(Opcodes.IADD);
            v.visitInsn(Opcodes.IRETURN);
        }, () -> 2);
        cw.visitEnd();
        return cw.toByteArray();
    }

    @Test
    void boundGoesToTheLinkUnboundToItsOwnBody() throws Exception {
        Class<?> k = new Loader().define(fake());
        var f = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
        f.setAccessible(true);
        var u = (sun.misc.Unsafe) f.get(null);
        Object shell = u.allocateInstance(k);
        var mobField = k.getDeclaredField("mob");
        mobField.setAccessible(true);
        // Mob 은 추상이라 구체 하위 클래스를 즉석에서 만든다(Unsafe 할당이라 생성자·추상 메서드는 불리지 않는다)
        ClassWriter sub = new ClassWriter(0);
        sub.visit(Opcodes.V21, Opcodes.ACC_PUBLIC, "org/domi/furnace/compat/shimgen/GuardedMob", null, "net/minecraft/world/entity/Mob", null);
        sub.visitEnd();
        byte[] sb = sub.toByteArray();
        var mob = (net.minecraft.world.entity.Mob) u.allocateInstance(new Loader().defineAny("org.domi.furnace.compat.shimgen.GuardedMob", sb));
        // Unsafe 로 할당하면 필드 초기화가 없다 — 숨은 칸을 직접 채운다
        var cs = net.minecraft.world.entity.Mob.class.getDeclaredField("furnaceChildShells");
        cs.setAccessible(true);
        cs.set(mob, new java.util.concurrent.ConcurrentHashMap<String, Object>());
        mobField.set(shell, mob);
        var read = k.getMethod("read", int.class);
        assertEquals(8, read.invoke(shell, 1));   // 묶이지 않음 → 자기 몸통 1+7
        mob.furnaceChildShells.put("k", shell);
        assertEquals(43, read.invoke(shell, 1));  // 묶임 → 연결 쪽 1+42
    }
}
