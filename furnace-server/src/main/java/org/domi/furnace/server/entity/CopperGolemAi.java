// 바닐라 CopperGolemAi: 구리 골렘 브레인 — 상자 옮기기, 가까운 플레이어 보기, 쉬는 동안 어슬렁거리기.
package org.domi.furnace.server.entity;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.entity.ai.behavior.AnimalPanic;
import org.domi.furnace.server.entity.ai.behavior.BehaviorControl;
import org.domi.furnace.server.entity.ai.behavior.CountDownCooldownTicks;
import org.domi.furnace.server.entity.ai.behavior.DoNothing;
import org.domi.furnace.server.entity.ai.behavior.InteractWithDoor;
import org.domi.furnace.server.entity.ai.behavior.LookAtTargetSink;
import org.domi.furnace.server.entity.ai.behavior.MoveToTargetSink;
import org.domi.furnace.server.entity.ai.behavior.RandomStroll;
import org.domi.furnace.server.entity.ai.behavior.RunOne;
import org.domi.furnace.server.entity.ai.behavior.SetEntityLookTargetSometimes;
import org.domi.furnace.server.entity.ai.behavior.TransportItemsBetweenContainers;
import org.domi.furnace.server.entity.ai.behavior.TransportItemsBetweenContainers.Interaction;
import org.domi.furnace.server.entity.ai.behavior.UniformInt;
import org.domi.furnace.server.entity.ai.brain.Activity;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.MemoryStatus;
import org.domi.furnace.server.entity.ai.brain.SensorType;

@VanillaPort("net.minecraft.world.entity.animal.coppergolem.CopperGolemAi")
public final class CopperGolemAi {

    private CopperGolemAi() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static Brain<CopperGolem> makeBrain() {
        Brain<CopperGolem> brain = new Brain<>(List.of(MemoryModuleType.IS_PANICKING, MemoryModuleType.HURT_BY, MemoryModuleType.HURT_BY_ENTITY,
                MemoryModuleType.NEAREST_LIVING_ENTITIES, MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, MemoryModuleType.WALK_TARGET,
                MemoryModuleType.LOOK_TARGET, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, MemoryModuleType.PATH, MemoryModuleType.GAZE_COOLDOWN_TICKS,
                MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS, MemoryModuleType.VISITED_BLOCK_POSITIONS,
                MemoryModuleType.UNREACHABLE_TRANSPORT_BLOCK_POSITIONS, MemoryModuleType.DOORS_TO_CLOSE),
                (List) List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.HURT_BY));
        brain.addActivity(Activity.CORE, 0, List.of(new AnimalPanic(1.5F), new LookAtTargetSink(45, 90), new MoveToTargetSink(), InteractWithDoor.create(),
                new CountDownCooldownTicks(MemoryModuleType.GAZE_COOLDOWN_TICKS), new CountDownCooldownTicks(MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS)));
        brain.addActivity(Activity.IDLE, List.of(
                p(0, new TransportItemsBetweenContainers(1.0F, s -> B.isTag(s, "minecraft:copper_chests"),
                        s -> B.is(s, "chest") || B.is(s, "trapped_chest"), 32, 8,
                        Map.of(Interaction.PICKUP_ITEM, reached(CopperGolem.State.GETTING_ITEM, "minecraft:entity.copper_golem.no_item_get"),
                                Interaction.PICKUP_NO_ITEM, reached(CopperGolem.State.GETTING_NO_ITEM, "minecraft:entity.copper_golem.no_item_no_get"),
                                Interaction.PLACE_ITEM, reached(CopperGolem.State.DROPPING_ITEM, "minecraft:entity.copper_golem.item_drop"),
                                Interaction.PLACE_NO_ITEM, reached(CopperGolem.State.DROPPING_NO_ITEM, "minecraft:entity.copper_golem.item_no_drop")),
                        mob -> {
                            if (mob instanceof CopperGolem golem) {
                                golem.clearOpenedChestPos();
                                golem.setState(CopperGolem.State.IDLE);
                            }
                        },
                        t -> t.chest().hasOpeners(t))),
                p(1, SetEntityLookTargetSometimes.createPlayers(6.0F, UniformInt.of(40, 80))),
                p(2, new RunOne<CopperGolem>(Map.of(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT,
                        MemoryModuleType.TRANSPORT_ITEMS_COOLDOWN_TICKS, MemoryStatus.VALUE_PRESENT),
                        List.<Map.Entry<? extends BehaviorControl<? super CopperGolem>, Integer>>of(
                                w(RandomStroll.stroll(1.0F, 2, 2), 1), w(new DoNothing(30, 60), 1))))));
        brain.setCoreActivities(Set.of(Activity.CORE));
        brain.setDefaultActivity(Activity.IDLE);
        brain.useDefaultActivity();
        return brain;
    }

    private static Map.Entry<Integer, BehaviorControl<? super CopperGolem>> p(int prio, BehaviorControl<? super CopperGolem> b) { return Map.entry(prio, b); }

    private static Map.Entry<BehaviorControl<? super CopperGolem>, Integer> w(BehaviorControl<? super CopperGolem> b, int weight) { return Map.entry(b, weight); }

    /** 상자에 닿은 뒤: 1틱에 열고, 9틱에 소리, 60틱에 닫는다. */
    private static TransportItemsBetweenContainers.OnReached reached(CopperGolem.State state, String sound) {
        return (mob, target, tick) -> {
            if (!(mob instanceof CopperGolem golem)) return;
            if (tick == 1) {
                for (var chest : target.container().parts()) chest.startOpen(golem.level(), golem);
                golem.setOpenedChestPos(target.pos());
                golem.setState(state);
            }
            if (tick == 9) golem.playSound(sound, 1.0F, 1.0F);
            if (tick == 60) {
                for (var chest : target.container().parts()) {
                    if (golem.hasContainerOpen(chest.pos())) chest.stopOpen(golem.level(), golem);
                }
                golem.clearOpenedChestPos();
            }
        };
    }

    static void updateActivity(CopperGolem golem) { golem.golemBrain().setActiveActivityToFirstValid(List.of(Activity.IDLE)); }
}
