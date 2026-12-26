// PlayerCriticalHitEvent·EntityDamageEvent#weapon·DeathDropsSpawnedEvent.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.event.entity.DeathDropsSpawnedEvent;
import org.domi.furnace.api.event.entity.EntityDamageEvent;
import org.domi.furnace.api.event.entity.EntityDeathEvent;
import org.domi.furnace.api.event.player.PlayerCriticalHitEvent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.server.entity.LivingEntity;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.test.sample.CounterPlugin;
import org.junit.jupiter.api.Test;

class CombatApiTest {

    /** 다이아 검을 든 플레이어가 앞의 돼지를 damage 번 때린 결과를 모은다. */
    private static List<String> hit(java.util.function.Consumer<PlayerCriticalHitEvent> onCritical) {
        List<String> seen = new ArrayList<>();
        try (var server = FurnaceTestServer.builder().plugin(CounterPlugin.class).start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var events = server.api().events();
            if (onCritical != null) events.subscribe(plugin, PlayerCriticalHitEvent.class, onCritical::accept);
            events.subscribe(plugin, EntityDamageEvent.class, e -> seen.add("damage " + e.damage() + " " + e.isCritical() + " " + e.weapon().type()));
            events.subscribe(plugin, EntityDeathEvent.class, e -> e.drops().add(new ItemStack("minecraft:diamond", 3)));
            events.subscribe(plugin, DeathDropsSpawnedEvent.class, e -> {
                seen.add("drops " + e.entity().type() + " " + e.items().size());
                for (var item : e.items()) assertEquals("minecraft:item", item.type());
            });
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            tp.sync();
            tp.player().inventory().set(tp.player().heldSlot(), new ItemStack("minecraft:diamond_sword", 1));
            server.tick(40);   // 공격 세기가 다 차게
            tp.sync();
            var p = server.internals().playerByName("Dana");
            server.await(server.internals().world().submitAtChunk(p.chunkPos(), r -> {
                var level = r.level();
                var pig = (LivingEntity) Entities.create(level, "minecraft:pig");
                pig.moveTo(p.x() + 1.0, p.y(), p.z(), 0, 0);
                level.addFreshEntity(pig);
                r.attack(p, pig);
                pig.hurtBy(org.domi.furnace.server.entity.Entity.Damage.GENERIC_KILL, 1000f, p);
                return null;
            }));
            server.tick(2);
        }
        return seen;
    }

    @Test
    void vanillaHitHasWeaponAndNoCritical() {
        var seen = hit(null);
        assertEquals("damage 7.0 false minecraft:diamond_sword", seen.get(0), seen.toString());
        assertTrue(seen.stream().anyMatch(s -> s.startsWith("drops minecraft:pig ")), seen.toString());
    }

    @Test
    void pluginForcesCriticalWithItsOwnMultiplier() {
        var seen = hit(e -> {
            assertTrue(!e.vanillaCritical() && e.target() != null);
            e.setCritical(true);
            e.setMultiplier(2f);
        });
        assertEquals("damage 14.0 true minecraft:diamond_sword", seen.get(0), seen.toString());
    }

    @Test
    void playerDeathReportsSpawnedItems() {
        List<Integer> counts = new java.util.concurrent.CopyOnWriteArrayList<>();
        try (var server = FurnaceTestServer.builder().plugin(CounterPlugin.class).start()) {
            var plugin = server.plugin(CounterPlugin.class);
            server.api().events().subscribe(plugin, DeathDropsSpawnedEvent.class, e -> counts.add(e.items().size()));
            TestPlayer tp = server.join("Dana");
            server.awaitPlayersTicking();
            tp.sync();
            tp.player().inventory().set(0, new ItemStack("minecraft:dirt", 4));
            tp.player().inventory().set(1, new ItemStack("minecraft:stone", 2));
            server.tick(5);
            tp.sync();
            tp.player().setHealth(0f);
            server.tickUntil(() -> !counts.isEmpty(), "DeathDropsSpawnedEvent");
            server.tick(3);   // 두 번 불리지 않는지
        }
        assertEquals(List.of(2), counts);
    }
}
