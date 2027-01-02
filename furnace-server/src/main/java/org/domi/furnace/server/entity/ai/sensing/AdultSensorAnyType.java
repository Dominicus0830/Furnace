// 바닐라 AdultSensorAnyType: 종류와 상관없이 "따라다닐 만한 순한 몹" 태그의 가장 가까운 어른을 기억한다.
package org.domi.furnace.server.entity.ai.sensing;

import org.domi.furnace.server.entity.AgeableMob;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.NearestVisibleLivingEntities;

public final class AdultSensorAnyType extends NearestAdultSensor {
    @Override
    protected void setNearestVisibleAdult(AgeableMob mob, NearestVisibleLivingEntities visible) {
        var adult = visible.findClosest(t -> t instanceof Mob m && m.type().is("minecraft:followable_friendly_mobs") && !m.isBaby()).map(Mob.class::cast);
        mob.getBrain().setMemory(MemoryModuleType.NEAREST_VISIBLE_ADULT, adult);
    }
}
