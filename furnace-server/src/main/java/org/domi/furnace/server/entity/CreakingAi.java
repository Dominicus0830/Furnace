// 바닐라 CreakingAi: 헤엄·바라보기·이동(CORE), 깨어난 뒤 공격 대상 고르기와 어슬렁(IDLE), 근접 공격(FIGHT).
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.behavior.*;
import org.domi.furnace.server.entity.ai.brain.Activity;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.MemoryStatus;
import org.domi.furnace.server.entity.ai.brain.SensorType;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.monster.creaking.CreakingAi")
public final class CreakingAi {
    private CreakingAi() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static Brain<Creaking> makeBrain(Creaking self) {
        Brain<Creaking> b = new Brain<>(List.of(MemoryModuleType.NEAREST_LIVING_ENTITIES, MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES,
                MemoryModuleType.NEAREST_VISIBLE_PLAYER, MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER, MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYERS, MemoryModuleType.LOOK_TARGET,
                MemoryModuleType.WALK_TARGET, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH, MemoryModuleType.ATTACK_TARGET,
                MemoryModuleType.ATTACK_COOLING_DOWN),
                (List) List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.NEAREST_PLAYERS));
        initCore(b);
        initIdle(b);
        initFight(self, b);
        b.setCoreActivities(Set.of(Activity.CORE));
        b.setDefaultActivity(Activity.IDLE);
        b.useDefaultActivity();
        return b;
    }

    private static Map.Entry<BehaviorControl<? super Creaking>, Integer> w(BehaviorControl<? super Creaking> b, int weight) { return Map.entry(b, weight); }

    private static void initCore(Brain<Creaking> brain) {
        brain.addActivity(Activity.CORE, 0, List.of(new Swim(0.8F) {
            @Override
            protected boolean checkExtraStartConditions(ChunkLevel level, Mob mob) {
                return mob instanceof Creaking c && c.canMove() && super.checkExtraStartConditions(level, mob);
            }
        }, new LookAtTargetSink(45, 90), new MoveToTargetSink()));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void initIdle(Brain<Creaking> brain) {
        brain.addActivity(Activity.IDLE, 10, List.of(
                StartAttacking.<Creaking>create(Creaking::isActive,
                        c -> c.creakingBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER).map(p -> (Targetable) p)),
                SetEntityLookTargetSometimes.create(8.0F, UniformInt.of(30, 60)),
                new RunOne<Creaking>(List.<Map.Entry<? extends BehaviorControl<? super Creaking>, Integer>>of(w(RandomStroll.stroll(0.3F), 2),
                        w(SetWalkTargetFromLookTarget.create(0.3F, 3), 2), w(new DoNothing(30, 60), 1)))));
    }

    private static void initFight(Creaking self, Brain<Creaking> brain) {
        brain.addActivityWithConditions(Activity.FIGHT, 10, List.of(SetWalkTargetFromAttackTargetIfTargetOutOfReach.create(1.0F),
                MeleeAttack.create(mob -> mob instanceof Creaking c && c.canMove(), 40),
                StopAttackingIfTargetInvalid.<Creaking>create(t -> !stillReachable(self, t))),
                Set.of(Map.entry(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT)));
    }

    /** isAttackTargetStillReachable: 지금 보이며 칠 수 있는 플레이어 목록에 있어야 한다. */
    private static boolean stillReachable(Creaking self, Targetable target) {
        return target instanceof Player p && self.creakingBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYERS)
                .map(list -> list.contains(p)).orElse(false);
    }

    public static void updateActivity(Creaking c) {
        if (!c.canMove()) c.creakingBrain().useDefaultActivity();
        else c.creakingBrain().setActiveActivityToFirstValid(List.of(Activity.FIGHT, Activity.IDLE));
    }
}
