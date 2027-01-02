// 바닐라 ValidateNearbyPoi: 기억한 POI 가 16칸 안인데 그 종류가 더는 아니면 기억을 지우고, 남이 차지한 침대면 티켓도 돌려준다.
package org.domi.furnace.server.entity.ai.behavior;

import java.util.function.Predicate;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Villager;
import org.domi.furnace.server.entity.AABB;
import org.domi.furnace.server.entity.ai.brain.GlobalPos;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.world.poi.PoiType;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.ai.behavior.ValidateNearbyPoi")
public final class ValidateNearbyPoi {
    private static final int MAX_DISTANCE = 16;

    private ValidateNearbyPoi() {}

    public static OneShot<Mob> create(Predicate<PoiType> poiPredicate, MemoryModuleType<GlobalPos> memory) {
        return new OneShot<>() {
            @Override
            protected boolean trigger(ChunkLevel level, Mob mob, long time) {
                int every = level.game().i(org.domi.furnace.server.config.game.GameKeys.VILLAGER_POI_CHECK);
                if (every > 1 && (time + mob.id()) % every != 0) return false;
                if (!present(mob, memory)) return false;
                GlobalPos g = mob.getBrain().getMemory(memory).get();
                Pos pos = g.pos();
                if (!level.dimension().equals(g.dimension()) || !closerToCenterThan(pos, mob, MAX_DISTANCE)) return false;
                if (!level.poiManager().exists(pos, poiPredicate)) {
                    mob.getBrain().eraseMemory(memory);
                } else if (bedIsOccupied(level, pos, mob)) {
                    mob.getBrain().eraseMemory(memory);
                    if (!bedIsOccupiedByVillager(level, pos)) {
                        level.poiManager().release(pos);   // 1.21.4: 자는 주민의 티켓은 두고 온다
                        level.debugPoiChanged(pos);
                    }
                }
                return true;
            }
        };
    }

    private static boolean bedIsOccupied(ChunkLevel level, Pos pos, Mob mob) {
        int st = level.getBlockState(pos);
        return B.isTag(st, "minecraft:beds") && B.prop("occupied").is(st) && !(mob instanceof LivingEntity le && le.isSleeping());
    }

    private static boolean bedIsOccupiedByVillager(ChunkLevel level, Pos pos) {
        var box = new AABB(pos.x(), pos.y(), pos.z(), pos.x() + 1.0, pos.y() + 1.0, pos.z() + 1.0);
        return !level.getEntitiesOfClass(Villager.class, box, LivingEntity::isSleeping).isEmpty();
    }

    /** Vec3i.closerToCenterThan(position, d): 칸 가운데까지 거리 < d. */
    public static boolean closerToCenterThan(Pos p, Mob mob, double d) {
        double dx = p.x() + 0.5 - mob.x(), dy = p.y() + 0.5 - mob.y(), dz = p.z() + 0.5 - mob.z();
        return dx * dx + dy * dy + dz * dz < d * d;
    }
}
