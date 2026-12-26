// 몹이 스스로 순간이동할 때의 EntityTeleportEvent 자리(Paper LivingEntity.randomTeleport, Shulker.teleportSomewhere, TamableAnimal.maybeTeleportTo, ThrownEnderpearl.onHit).
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.plugin.GameEvents;
import org.domi.furnace.server.plugin.GameEvents.TeleportTarget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class EntityTeleportHooksTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private final List<TeleportTarget> asked = new ArrayList<>();
    private UnaryOperator<TeleportTarget> answer = t -> t;

    private EntityEventHooksTest.Lvl level() {
        var level = new EntityEventHooksTest.Lvl();
        level.events = new GameEvents() {
            @Override
            public TeleportTarget entityTeleport(Entity e, TeleportTarget to) {
                asked.add(to);
                return answer.apply(to);
            }
        };
        return level;
    }

    @Test
    void randomTeleportAsksOnceItFoundAPlaceAndUsesOnlyThePosition() {
        var level = level();
        var cow = EntityEventHooksTest.put(level, new Cow(level, level.nextEntityId()), 0.5, 0.5);
        assertFalse(cow.randomTeleport(5.5, -62.5, 5.5, false), "땅속");
        assertEquals(List.of(), asked, "갈 자리가 없으면 묻지 않는다");
        assertTrue(cow.randomTeleport(5.5, -55, 5.5, false));
        assertEquals(1, asked.size());
        assertEquals(-60.0, asked.get(0).y(), 1e-9, "내려앉은 자리를 묻는다");
        assertEquals(5.5, cow.x());
        answer = t -> new TeleportTarget("minecraft:the_nether", 7.5, -60, 7.5, 90, 45);
        assertTrue(cow.randomTeleport(2.5, -60, 2.5, false));
        assertEquals(7.5, cow.x());
        assertEquals(0.0F, cow.yRot(), "시선과 월드는 버린다");
        answer = t -> null;
        assertNull(cow.tryRandomTeleport(2.5, -60, 2.5, false));
        assertFalse(cow.randomTeleport(2.5, -60, 2.5, false));
        assertEquals(7.5, cow.x());
    }

    @Test
    void shulkerStaysWhenRefusedAndMovesToTheGivenCell() {
        var level = level();
        var shulker = EntityEventHooksTest.put(level, new Shulker(level, level.nextEntityId()), 0.5, 0.5);
        answer = t -> null;
        for (int i = 0; i < 200 && asked.isEmpty(); i++) assertFalse(shulker.teleportSomewhere());
        assertEquals(1, asked.size(), "거절하면 그 자리에서 그만둔다");
        assertEquals(0.5, shulker.x());
        answer = t -> new TeleportTarget(t.dimension(), 6.9, -60, 6.1, t.yaw(), t.pitch());
        boolean moved = false;
        for (int i = 0; i < 200 && !moved; i++) moved = shulker.teleportSomewhere();
        assertTrue(moved);
        assertEquals(6.5, shulker.x());
        assertEquals(6.5, shulker.z());
    }

    @Test
    void petAsksBeforeJumpingToItsOwner() {
        var level = level();
        var owner = EntityEventHooksTest.player();
        level.player = owner;
        var wolf = EntityEventHooksTest.put(level, new Wolf(level, level.nextEntityId()), 30.5, 30.5);
        wolf.tame(owner);
        answer = t -> null;
        // 앉히지 않은 길들인 늑대: 주인이 12칸 넘게 떨어져 있으면 FollowOwnerGoal 이 순간이동 자리를 찾는다
        var goal = new org.domi.furnace.server.entity.ai.goal.FollowOwnerGoal(wolf, 1.0, 10.0F, 2.0F, false);
        assertTrue(goal.canUse());
        goal.start();
        for (int i = 0; i < 500; i++) goal.tick();
        assertTrue(asked.size() > 50, "거절하면 다른 자리를 더 찾는다");
        assertEquals(30.5, wolf.x());
        answer = t -> new TeleportTarget(t.dimension(), t.x(), t.y(), t.z(), 33, 12);
        for (int i = 0; i < 500 && wolf.yRot() != 33.0F; i++) goal.tick();
        assertTrue(Math.abs(wolf.x() - owner.x()) < 5);
        assertEquals(33.0F, wolf.yRot());
    }
}
