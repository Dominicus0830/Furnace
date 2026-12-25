package org.domi.furnace.compat.nms;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.domi.furnace.api.internal.ChunkInternals.BrainEdit;
import org.domi.furnace.api.internal.ChunkInternals.TargetTest;
import org.domi.furnace.compat.nms.link.LinkTarget;

/**
 * 바닐라 {@code Sensor} 의 감지 판정 정적 메서드(연결 줄 0-other.links, 2026-12-05): 판정은 몹 두뇌의 공격 목표 기억과 서버 조건 검사를 함께 보므로
 * 서버 {@code Sensor} 의 같은 이름 메서드로 보낸다. 바닐라 감지기는 늘 몹이 부르므로 몹이 아닌 생물(플레이어 등)은 UnsupportedNmsCall.
 */
public final class NmsBrainLinks {
    private NmsBrainLinks() {}

    @LinkTarget(check = "read=any")
    public static boolean isEntityTargetable(net.minecraft.server.level.ServerLevel level, LivingEntity self, LivingEntity target) { return test("Sensor#isEntityTargetable", self, target, TargetTest.TARGETABLE); }

    @LinkTarget(check = "read=any")
    public static boolean isEntityAttackable(net.minecraft.server.level.ServerLevel level, LivingEntity self, LivingEntity target) { return test("Sensor#isEntityAttackable", self, target, TargetTest.ATTACKABLE); }

    @LinkTarget(check = "read=any")
    public static boolean isEntityAttackableIgnoringLineOfSight(net.minecraft.server.level.ServerLevel level, LivingEntity self, LivingEntity target) {
        return test("Sensor#isEntityAttackableIgnoringLineOfSight", self, target, TargetTest.ATTACKABLE_IGNORING_LINE_OF_SIGHT);
    }

    private static boolean test(String what, LivingEntity self, LivingEntity target, TargetTest test) {
        if (!(self instanceof Mob)) throw new UnsupportedNmsCall(what, "only a mob's sensors judge targets on this server (the owner is " + self.getClass().getSimpleName() + ")");
        return (Boolean) self.furnaceBrainEdit(what, new BrainEdit.Targetable(target.getUUID(), test));
    }
}
