package org.domi.furnace.compat.shimgen;

import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * 서버의 가상 호출로 보내는 엔티티 메서드(2026-12-22, docs/compat/entity-server-virtuals-2026-12-22.md).
 *
 * <p>종류마다 재정의한 바닐라 메서드({@code addAdditionalSaveData} 88곳 …)의 일은 서버 엔티티의 같은 재정의가 이미 한다. 그래서 어느 클래스의 것이든 몸통은 "서버 엔티티의
 * 가상 메서드 한 번"이다. Paper 몸통을 복사하면 안 된다 — 상위로 올라가다 서버 호출을 만나 같은 일을 두 번 한다. 바닐라에서 추상이라 맨 위({@code Entity})에 손 몸통을
 * 둘 수 없는 두 메서드를 여기서 만든다({@code aiStep}·{@code baseTick} 등 몸통이 있는 것은 손 shim 맨 위에만 있고 ShellMerge 가 하위 재선언을 뺀다).
 */
final class ServerVirtuals {
    static final String ENTITY = "net/minecraft/world/entity/Entity";
    /** 메서드 → {@code Entity} 의 손 몸통(같은 서술자, protected final). */
    private static final Map<String, String> TARGETS = Map.of(
            "addAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueOutput;)V", "furnaceAddAdditional",
            "readAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueInput;)V", "furnaceReadAdditional");

    /**
     * 손 맨 위 몸통({@code LivingEntity#aiStep} …)이 접속한 플레이어에게는 던지는 메서드의 플레이어 재선언. 서버 플레이어의 틱은 이 단위로 나뉘지 않는다. 재선언을 빼거나
     * Paper 몸통을 복사하면 "있음"으로 세지므로 던지는 껍데기로 남긴다.
     */
    private static final Map<String, Set<String>> PLAYER_SHELLS = Map.of("net/minecraft/world/entity/player/Player", Set.of("aiStep()V", "jumpFromGround()V"));

    private ServerVirtuals() {}

    /** 늘 던지는 껍데기로 남기는 재선언인가. */
    static boolean staysShell(String owner, String key) { return PLAYER_SHELLS.getOrDefault(owner, Set.of()).contains(key); }

    /** owner 가 엔티티이고 key 가 서버로 보내는 메서드인가. superOf: 내부 이름 → 상위 내부 이름(없으면 null). */
    static boolean is(String owner, String key, UnaryOperator<String> superOf) {
        if (!TARGETS.containsKey(key)) return false;
        for (String c = owner; c != null; c = superOf.apply(c)) if (c.equals(ENTITY)) return true;
        return false;
    }

    /** {@code furnaceXxx(tag); return;} — 스택 2, 지역 변수 2. */
    static void body(MethodVisitor mv, String owner, String key) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, owner, TARGETS.get(key), key.substring(key.indexOf('(')), false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(2, 2);
        mv.visitEnd();
    }
}
