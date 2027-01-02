// 바닐라 LivingEntity.checkFallDamage 의 착지 입자: 땅에 닿은 순간 낙하 거리가 SAFE_FALL_DISTANCE 를 1 이상 넘고 발밑이 공기가 아니면
// 발 밑 블록 입자(minecraft:block)를 개수 = (int)(150 × min(0.2F + floor(낙하 + 1e-6 - 안전)/15.0, 2.5)), 퍼짐 0, 속도 0.15000000596046448 로 뿌린다.
// 위치는 엔티티 (x,y,z) 인데, 발밑 칸(getOnPosLegacy)이 엔티티가 선 칸과 x·z 가 다르면(모서리에 걸쳐 선 경우) 그 칸 위 가장자리로 당긴다.
// 몹(LivingEntity.checkFallDamage)과 플레이어(ServerPlayer.doCheckFallDamage → super.checkFallDamage)가 같은 식을 쓴다.
// 철퇴 착지 입자(dust_pillar)는 spawnMaceDustPillar — 플레이어 전용(ServerPlayer.checkFallDamage).
// 차이(미구현): 같은 메서드의 onChangedBlock(착지 때 위치 변경 효과 재실행)·updateInWaterStateAndDoWaterCurrentPushing 는 여기서 하지 않는다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;

public final class LandingParticles {
    private LandingParticles() {}

    /** calculateFallPower: 안전 거리를 넘은 낙하량. */
    public static double fallPower(double fallDistance, double safeFall) { return fallDistance + 1.0E-6 - safeFall; }

    /** 개수: (int)(150 × min(0.2F + d/15.0, 2.5)), d = max(0, floor(낙하량)). */
    public static int count(double fallDistance, double safeFall) {
        double power = Math.max(0, (int) Math.floor(fallPower(fallDistance, safeFall)));
        return (int) (150.0 * Math.min(0.2F + power / 15.0, 2.5));
    }

    /**
     * @param feet  엔티티가 선 칸(blockPosition)
     * @param on    발밑 칸(getOnPosLegacy)
     * @param state 발밑 칸의 블록 상태
     */
    public static void spawn(ChunkLevel level, double x, double y, double z, Pos feet, Pos on, int state, double fallDistance, double safeFall) {
        if (level == null || !(Math.floor(fallPower(fallDistance, safeFall)) > 0.0) || state < 0 || B.isAir(state)) return;
        if (on.x() != feet.x() || on.z() != feet.z()) {
            double dx = x - on.x() - 0.5, dz = z - on.z() - 0.5;
            double max = Math.max(Math.abs(dx), Math.abs(dz));
            x = on.x() + 0.5 + dx / max * 0.5;
            z = on.z() + 0.5 + dz / max * 0.5;
        }
        level.sendParticles(new ParticleOptions.Block("minecraft:block", state), x, y, z, count(fallDistance, safeFall), 0.0, 0.0, 0.0, 0.15000000596046448);
    }

    /**
     * 바닐라 ServerPlayer.checkFallDamage 의 철퇴 착지 입자: {@code spawnExtraParticlesOnFall} 가 켜진 채 땅에 닿고 낙하 거리가 0 보다 크면
     * 발밑 칸(getOnPosLegacy) 가운데 + (0, 0.5, 0) 에 {@code dust_pillar}(그 칸 블록 상태) 를 (int)clamp(50.0 × 낙하 거리, 0, 200) 개, 퍼짐 0.3, 속도 0.15 로
     * 뿌리고 표시를 끈다. 표시가 꺼져 있으면 아무것도 하지 않는다.
     */
    public static boolean spawnMaceDustPillar(ChunkLevel level, PlayerVitals vitals, int bx, int by, int bz, int state, double fallDistance) {
        if (level == null || state < 0 || !(fallDistance > 0.0) || !vitals.spawnExtraParticlesOnFall()) return false;
        int count = (int) Math.clamp(50.0 * fallDistance, 0.0, 200.0);
        level.sendParticles(new ParticleOptions.Block("minecraft:dust_pillar", state), bx + 0.5, by + 0.5 + 0.5, bz + 0.5, count,
                0.30000001192092896, 0.30000001192092896, 0.30000001192092896, 0.15000000596046448);
        vitals.setSpawnExtraParticlesOnFall(false);
        return true;
    }
}
