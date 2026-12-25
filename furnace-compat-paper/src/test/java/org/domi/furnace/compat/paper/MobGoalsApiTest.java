package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.destroystokyo.paper.entity.ai.Goal;
import com.destroystokyo.paper.entity.ai.GoalKey;
import com.destroystokyo.paper.entity.ai.GoalType;
import com.destroystokyo.paper.entity.ai.MobGoals;
import com.destroystokyo.paper.entity.ai.PaperVanillaGoal;
import com.destroystokyo.paper.entity.ai.VanillaGoal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.entity.Chicken;
import org.bukkit.entity.Mob;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper 몹 목표 API(Bukkit.getMobGoals): 바닐라 목표 이름표·깃발 보기, 플러그인 목표 넣기·돌기·빼기, 바닐라 목표 빼기·다시 넣기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MobGoalsApiTest {

    FurnaceTestServer server;
    TestPlayer tp;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        tp = server.join("PaperGoals");
        server.tick(3);
        var loc = tp.player().location();
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
    }

    @AfterAll
    void stop() { if (server != null) server.close(); }

    <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    <T extends Mob> T spawn(EntityType<?> type, Class<T> api, double dx) {
        net.minecraft.world.entity.Mob m = (net.minecraft.world.entity.Mob) type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        assertTrue(on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM)));
        return api.cast(m.getBukkitEntity());
    }

    static Set<String> keys(java.util.Collection<? extends Goal<?>> goals) {
        return goals.stream().map(g -> g.getKey().getNamespacedKey().getKey()).collect(Collectors.toSet());
    }

    /** 시험용 Paper 목표: 늘 쓸 수 있고, 시작·멈춤을 적는다. */
    static final class Probe implements Goal<Chicken> {
        static final GoalKey<Chicken> KEY = GoalKey.of(Chicken.class, new NamespacedKey("test", "probe"));
        final List<String> log = new CopyOnWriteArrayList<>();
        @Override public boolean shouldActivate() { return true; }
        @Override public void start() { log.add("start"); }
        @Override public void stop() { log.add("stop"); }
        @Override public GoalKey<Chicken> getKey() { return KEY; }
        @Override public EnumSet<GoalType> getTypes() { return EnumSet.of(GoalType.MOVE, GoalType.LOOK); }
    }

    @Test
    void vanillaGoalsHavePaperKeysAndTypes() {
        MobGoals goals = Bukkit.getMobGoals();
        Chicken c = spawn(EntityType.CHICKEN, Chicken.class, 0.5);
        try {
            assertEquals(Set.of("float", "panic", "breed", "tempt", "follow_parent", "water_avoiding_random_stroll", "look_at_player", "random_look_around"),
                    keys(goals.getAllGoals(c)));
            // 깃발 없는 바닐라 목표는 Paper 처럼 UNKNOWN_BEHAVIOR 로 보인다
            assertEquals(Set.of("follow_parent"), keys(goals.getAllGoals(c, GoalType.UNKNOWN_BEHAVIOR)));
            assertEquals(Set.of("float"), keys(goals.getAllGoals(c, GoalType.JUMP)));
            assertTrue(goals.hasGoal(c, VanillaGoal.BREED));
            Goal<org.bukkit.entity.Creature> panic = goals.getGoal((org.bukkit.entity.Creature) c, VanillaGoal.PANIC);
            assertInstanceOf(PaperVanillaGoal.class, panic);
            assertSame(panic, goals.getGoal((org.bukkit.entity.Creature) c, VanillaGoal.PANIC), "같은 서버 목표는 같은 Paper 목표");
            assertEquals(EnumSet.of(GoalType.MOVE), panic.getTypes());
            assertTrue(goals.getAllGoals(c, GoalType.TARGET).isEmpty());

            // 바닐라 목표 빼기·같은 목표 다시 넣기
            Goal<org.bukkit.entity.Animals> breed = goals.getGoal((org.bukkit.entity.Animals) c, VanillaGoal.BREED);
            goals.removeGoal(c, VanillaGoal.BREED);
            assertFalse(goals.hasGoal(c, VanillaGoal.BREED));
            goals.addGoal((org.bukkit.entity.Animals) c, 2, breed);
            assertSame(breed, goals.getGoal((org.bukkit.entity.Animals) c, VanillaGoal.BREED));
            goals.removeAllGoals(c, GoalType.UNKNOWN_BEHAVIOR);
            assertNull(goals.getGoal(c, VanillaGoal.FOLLOW_PARENT));
        } finally {
            on(() -> { c.remove(); return null; });
        }
    }

    @Test
    void innerClassGoalsUseTheVanillaClassName() {
        MobGoals goals = Bukkit.getMobGoals();
        org.bukkit.entity.Skeleton s = spawn(EntityType.SKELETON, org.bukkit.entity.Skeleton.class, -2.5);
        try {
            // 활 없는 스켈레톤의 근접 공격은 바닐라의 이름 없는 클래스(AbstractSkeleton$1) — Paper 이름표 abstract_skeleton_melee
            Goal<org.bukkit.entity.AbstractSkeleton> melee = goals.getGoal(s, VanillaGoal.ABSTRACT_SKELETON_MELEE);
            assertSame(VanillaGoal.ABSTRACT_SKELETON_MELEE, melee == null ? null : melee.getKey());
            // NearestAttackableTargetGoal → Paper 는 TargetGoal 을 떼어 nearest_attackable
            assertEquals(Set.of("hurt_by", "nearest_attackable"), keys(goals.getAllGoals(s, GoalType.TARGET)));
            assertTrue(goals.hasGoal(s, VanillaGoal.RESTRICT_SUN));
        } finally {
            on(() -> { s.remove(); return null; });
        }
    }

    @Test
    void pluginGoalRunsAndIsRemoved() {
        MobGoals goals = Bukkit.getMobGoals();
        Chicken c = spawn(EntityType.CHICKEN, Chicken.class, 2.5);
        try {
            Probe probe = new Probe();
            goals.addGoal(c, 0, probe);
            assertTrue(goals.hasGoal(c, Probe.KEY));
            assertSame(probe, goals.getGoal(c, Probe.KEY));
            assertTrue(goals.getAllGoals(c, GoalType.LOOK).contains(probe));
            assertFalse(goals.getAllGoalsWithout(c, GoalType.MOVE).contains(probe));
            server.tick(6);
            assertEquals(List.of("start"), probe.log);
            assertTrue(goals.getRunningGoals(c, GoalType.MOVE).contains(probe));
            assertFalse(goals.getRunningGoals(c).contains(goals.getGoal(c, VanillaGoal.WATER_AVOIDING_RANDOM_STROLL)), "MOVE 를 쥔 0 순위 목표가 돈다");
            goals.removeGoal(c, probe);
            assertFalse(goals.hasGoal(c, Probe.KEY));
            assertEquals(List.of("start", "stop"), probe.log);
        } finally {
            on(() -> { c.remove(); return null; });
        }
    }
}
