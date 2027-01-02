// 바닐라 1.21.8 HappyGhastAi: 아기 행복한 가스트의 브레인 — core/idle/panic.
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.domi.furnace.server.entity.ai.behavior.*;
import org.domi.furnace.server.entity.ai.brain.Activity;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.MemoryStatus;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.animal.HappyGhastAi")
public final class HappyGhastAi {
    private static final UniformInt ADULT_FOLLOW_RANGE = UniformInt.of(3, 16);

    private HappyGhastAi() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Brain<HappyGhast> makeBrain(Brain<HappyGhast> brain) {
        brain.addActivity(Activity.CORE, 0, (List) List.of(new Swim(0.8F), AnimalPanic.flying(2.0F, 0), new LookAtTargetSink(45, 90), new MoveToTargetSink(),
                new CountDownCooldownTicks(MemoryModuleType.TEMPTATION_COOLDOWN_TICKS)));
        brain.addActivity(Activity.IDLE, (List) List.of(
                Map.entry(1, new FollowTemptation(m -> 1.25F, m -> 3.0, true)),
                Map.entry(2, BabyFollowAdult.create(ADULT_FOLLOW_RANGE, m -> 1.1F, MemoryModuleType.NEAREST_VISIBLE_PLAYER, true)),
                Map.entry(3, BabyFollowAdult.create(ADULT_FOLLOW_RANGE, m -> 1.1F, MemoryModuleType.NEAREST_VISIBLE_ADULT, true)),
                Map.entry(4, new RunOne(List.of(Map.entry(RandomStroll.fly(1.0F), 1), Map.entry(SetWalkTargetFromLookTarget.create(1.0F, 3), 1))))));
        brain.addActivityWithConditions(Activity.PANIC, (List) List.of(), Set.of(Map.entry(MemoryModuleType.IS_PANICKING, MemoryStatus.VALUE_PRESENT)));
        brain.setCoreActivities(Set.of(Activity.CORE));
        brain.setDefaultActivity(Activity.IDLE);
        brain.useDefaultActivity();
        return brain;
    }

    static void updateActivity(HappyGhast ghast) { ghast.happyGhastBrain().setActiveActivityToFirstValid(List.of(Activity.PANIC, Activity.IDLE)); }
}
