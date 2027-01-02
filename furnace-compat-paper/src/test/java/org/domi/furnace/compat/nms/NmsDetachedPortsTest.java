package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.raid.Raider;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.port.gen.EntityCorePorts;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/**
 * 아직 월드에 넣지 않은 몹({@code EntityType#create})에게 묻고 정하기: 이식 줄({@code detached=read|write}), 선택기 밖의 목표. 정한 값은 바로 읽히고
 * 넣은 뒤 서버 엔티티에도 그대로 있어야 한다(지형 다시 만들기가 구조물 몹을 이렇게 만든다).
 * 두뇌 기억과 막대 가속 상태는 전체 껍데기가 있어야 해서 {@code ShimBrainProbe} 가 본다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NmsDetachedPortsTest {

    FurnaceTestServer server;
    ServerLevel level;
    BlockPos at;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
        var loc = server.join("Detached").player().location();
        server.tick(3);
        at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
        level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
    }

    @AfterAll
    void stop() { if (server != null) server.close(); }

    private <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private <E extends Entity> E fresh(EntityType<E> type) {
        @SuppressWarnings("unchecked")
        E e = (E) type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        e.snapTo(at.x() + 0.5, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        return e;
    }

    private void add(Entity e) { assertTrue(on(() -> level.addFreshEntity(e))); }

    @Test
    void portWritesAreReadBackAndSurviveAdding() {
        var fox = fresh(EntityType.FOX);
        assertFalse(EntityCorePorts.Fox$isDefending(fox));
        EntityCorePorts.Fox$setDefending(fox, true);
        assertTrue(EntityCorePorts.Fox$isDefending(fox), "넣기 전에도 정한 값이 바로 읽힌다");
        add(fox);
        assertTrue(on(() -> EntityCorePorts.Fox$isDefending(fox)), "넣은 뒤에도 그대로");

        var hoglin = fresh(EntityType.HOGLIN);
        assertTrue(EntityCorePorts.Hoglin$isAdult(hoglin));
        EntityCorePorts.AgeableMob$setBaby(hoglin, true);
        assertFalse(EntityCorePorts.Hoglin$isAdult(hoglin));
        add(hoglin);
        assertFalse(on(() -> EntityCorePorts.Hoglin$isAdult(hoglin)));

        assertFalse(EntityCorePorts.Panda$isWeak(fresh(EntityType.PANDA)) && EntityCorePorts.Panda$isLazy(fresh(EntityType.PANDA)));
    }

    /** 난수를 쓰는 줄: 넣을 때 다시 돌려도 월드 밖에서 본 값과 같은 값이 나온다. */
    @Test
    void randomWritesReplayToTheSameValue() {
        var zombie = fresh(EntityType.ZOMBIE);
        EntityCorePorts.Zombie$randomizeReinforcementsChance(zombie);
        double before = reinforcements(zombie);
        assertTrue(before > 0.0 && before < 0.1, "뽑은 값 " + before);
        add(zombie);
        assertEquals(before, on(() -> reinforcements(zombie)));
    }

    private static double reinforcements(LivingEntity e) {
        return e.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SPAWN_REINFORCEMENTS_CHANCE).getBaseValue();
    }

    /** 선택기 밖의 목표(스켈레톤의 활 목표)도 넣을 때 진짜 몹의 같은 필드와 짝지어진다. */
    @Test
    void heldGoalsKeepTheirFieldsAfterAdding() {
        String key = "AbstractSkeleton#bowGoal", interval = "RangedBowAttackGoal#attackIntervalMin";
        Mob skeleton = fresh(EntityType.SKELETON);
        var goal = NmsEntityFields.namedGoal(skeleton, key, RangedBowAttackGoal.class);
        assertSame(goal, NmsEntityFields.namedGoal(skeleton, key, RangedBowAttackGoal.class));
        NmsGoals.setNamedField(goal, interval, 40);
        assertEquals(40, NmsGoals.namedField(goal, interval));
        add(skeleton);
        assertSame(goal, on(() -> NmsEntityFields.namedGoal(skeleton, key, RangedBowAttackGoal.class)), "넣기 전에 받은 목표가 진짜 목표의 보기다");
        assertEquals(40, on(() -> NmsGoals.namedField(goal, interval)));
    }

    @Test
    void aFreshRaiderHasNoRaid() { assertNull(NmsEntityFields.raid((Raider) fresh(EntityType.VINDICATOR)), "새 습격자는 습격에 들어 있지 않다"); }
}
