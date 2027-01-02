// 출처별 지금 값(바닐라 각 클래스의 registerDebugValues). 값이 없거나 그 출처가 그 종류를 내지 않으면 null.
// 바닐라와 다른 점: 목표·행동 이름은 Furnace 클래스 이름이고, 기억·가방의 글은 Furnace 객체의 글이다.
package org.domi.furnace.server.debug;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Bee;
import org.domi.furnace.server.entity.Breeze;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.InventoryCarrier;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.Villager;
import org.domi.furnace.server.entity.Warden;
import org.domi.furnace.server.entity.ai.WrappedGoal;
import org.domi.furnace.server.entity.ai.brain.BlockPosTracker;
import org.domi.furnace.server.entity.ai.brain.Brain;
import org.domi.furnace.server.entity.ai.brain.GlobalPos;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.PositionTracker;
import org.domi.furnace.server.entity.ai.brain.WalkTarget;
import org.domi.furnace.server.entity.ai.navigation.Path;

@VanillaPort({"net.minecraft.util.debug.DebugBrainDump", "net.minecraft.util.debug.DebugValueSource"})
public final class DebugSources {
    private DebugSources() {}

    /** 몹 하나가 낼 수 있는 종류들. */
    public static final int ENTITY_KINDS = DebugKind.ENTITY_PATHS.bit() | DebugKind.GOAL_SELECTORS.bit() | DebugKind.BRAINS.bit()
            | DebugKind.BEES.bit() | DebugKind.BREEZES.bit();

    public static DebugValues.Value of(ChunkLevel level, Entity e, DebugKind kind) {
        if (!(e instanceof Mob mob)) return null;
        return switch (kind) {
            case ENTITY_PATHS -> path(mob);
            case GOAL_SELECTORS -> goals(mob);
            case BRAINS -> mob.getBrain() == null ? null : brain(level, mob, mob.getBrain());
            case BEES -> mob instanceof Bee b ? new DebugValues.Bee(b.getHivePos(), b.getSavedFlowerPos(), b.travellingTicks(), b.blacklistedHives()) : null;
            case BREEZES -> mob instanceof Breeze b ? breeze(b) : null;
            default -> null;
        };
    }

    private static DebugValues.Value path(Mob mob) {
        Path p = mob.getNavigation().getPath();
        if (p == null || p.debugData() == null || p.debugData().targets().isEmpty()) return null;
        return new DebugValues.PathValue(p.canReach(), p.getNextNodeIndex(), p.getTarget(), p.nodes(), p.debugData(),
                mob.getNavigation().getMaxDistanceToWaypoint());
    }

    private static DebugValues.Value goals(Mob mob) {
        List<DebugValues.Goal> out = new ArrayList<>();
        for (WrappedGoal w : mob.goalSelector().visibleGoals()) {
            out.add(new DebugValues.Goal(w.getPriority(), w.isRunning(), w.getGoal().getClass().getSimpleName()));
        }
        return new DebugValues.Goals(out);
    }

    private static DebugValues.Value breeze(Breeze b) {
        var brain = b.getBrain();
        Integer target = brain.getMemory(MemoryModuleType.ATTACK_TARGET).map(t -> t.id()).orElse(null);
        Pos jump = brain.getMemory(MemoryModuleType.BREEZE_JUMP_TARGET).orElse(null);
        return new DebugValues.Breeze(target, jump);
    }

    private static DebugValues.Value brain(ChunkLevel level, Mob mob, Brain<?> brain) {
        String profession = "";
        int xp = 0;
        boolean golem = false;
        List<String> gossips = new ArrayList<>();
        if (mob instanceof Villager v) {
            profession = "minecraft:" + v.profession().replace("minecraft:", "");
            xp = v.villagerXp();
            golem = v.wantsToSpawnGolem(level.gameTime());
            v.getGossips().getGossipEntries().forEach((id, entries) -> {
                String name = DebugEntityNames.of(id);
                entries.forEach((type, value) -> gossips.add(name + ": " + type + ": " + value));
            });
        }
        String inventory = mob instanceof InventoryCarrier c && !c.getInventory().isEmpty() ? c.getInventory().toString() : "";
        int anger = mob instanceof Warden w ? w.getClientAngerLevel() : -1;
        List<String> activities = brain.getActiveActivities().stream().map(a -> a.getName()).toList();
        List<String> behaviors = new ArrayList<>();
        for (var b : brain.getRunningBehaviors()) behaviors.add(b.debugString());
        List<String> memories = new ArrayList<>();
        brain.forEachRegisteredMemory((type, value) -> {
            String s = "-";
            if (value != null) {
                Object o = value.getValue();
                if (type == MemoryModuleType.HEARD_BELL_TIME) s = (level.gameTime() - (Long) o) + " ticks ago";
                else s = describe(level, o) + (value.canExpire() ? " (ttl: " + value.getTimeToLive() + ")" : "");
            }
            String line = type.name().replace("minecraft:", "") + ": " + s;
            memories.add(line.length() > 255 ? line.substring(0, 252) + "..." : line);
        });
        memories.sort(null);
        Set<Pos> pois = new HashSet<>(), potential = new HashSet<>();
        for (var type : List.of(MemoryModuleType.JOB_SITE, MemoryModuleType.HOME, MemoryModuleType.MEETING_POINT)) {
            known(brain, type, pois);
        }
        known(brain, MemoryModuleType.POTENTIAL_JOB_SITE, potential);
        return new DebugValues.Brain(DebugEntityNames.of(mob), profession, xp, mob.health(), mob.maxHealth(), inventory, golem, anger, activities,
                behaviors, memories, gossips, pois, potential);
    }

    private static void known(Brain<?> brain, MemoryModuleType<GlobalPos> type, Set<Pos> out) {
        if (brain.hasMemoryValue(type)) brain.getMemory(type).ifPresent(g -> out.add(g.pos()));
    }

    private static String describe(ChunkLevel level, Object o) {
        return switch (o) {
            case null -> "-";
            case java.util.UUID id -> describe(level, level.entityByUuid(id));
            case Entity e -> DebugEntityNames.of(e);
            case WalkTarget w -> describe(level, w.getTarget());
            case org.domi.furnace.server.entity.ai.brain.EntityTracker t -> describe(level, t.getEntity());
            case org.domi.furnace.server.entity.Player p -> p.name();
            case GlobalPos g -> describe(level, g.pos());
            case BlockPosTracker t -> describe(level, t.currentBlockPosition());
            case java.util.Collection<?> c -> "[" + c.stream().map(x -> describe(level, x)).collect(java.util.stream.Collectors.joining(", ")) + "]";
            default -> o.toString();
        };
    }
}
