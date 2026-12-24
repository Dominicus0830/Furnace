// Furnace.protection()·Event#cancelledBy — "해도 되는가"를 묻는 것은 월드를 바꾸지 않고, MONITOR 는 안 불리고, 막은 플러그인 이름이 돌아온다.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.event.block.BlockBreakEvent;
import org.domi.furnace.api.event.block.BlockPlaceEvent;
import org.domi.furnace.api.event.entity.EntityDamageEvent;
import org.domi.furnace.api.protection.ProtectionResult;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.test.sample.CounterPlugin;
import org.junit.jupiter.api.Test;

class ProtectionApiTest {

    private static final String OVERWORLD = "minecraft:overworld";

    @Test
    void queriesAskPluginsWithoutChangingTheWorld() {
        try (var server = FurnaceTestServer.builder().plugin(CounterPlugin.class).start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var events = server.api().events();
            List<String> log = new ArrayList<>();
            events.subscribe(plugin, BlockBreakEvent.class, EventPriority.NORMAL, false, e -> {
                log.add("normal " + e.isSimulated());
                if (e.pos().x() == 3) e.setCancelled(true);
            });
            events.subscribe(plugin, BlockBreakEvent.class, EventPriority.MONITOR, false, e -> log.add("monitor"));
            events.subscribe(plugin, BlockPlaceEvent.class, e -> { if (e.pos().x() == 3) e.setCancelled(true); });
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            server.awaitPlayersTicking();
            tp.sync();
            var at = tp.player().location();
            int y = (int) Math.floor(at.y()) - 1;
            BlockPos open = new BlockPos(2, y, 2), guarded = new BlockPos(3, y, 2);
            var protection = server.api().protection();

            server.onRegion(open, () -> {
                var before = server.overworld().blockNow(open).map(b -> b.type());
                assertEquals(ProtectionResult.ALLOWED, protection.canBreak(tp.player(), OVERWORLD, open));
                var denied = protection.canBreak(tp.player(), OVERWORLD, guarded);
                assertEquals(new ProtectionResult(ProtectionResult.Rule.PLUGIN, plugin.name()), denied);
                assertEquals(before, server.overworld().blockNow(open).map(b -> b.type()), "묻기만 했으니 블록은 그대로");
                assertEquals(ProtectionResult.ALLOWED, protection.canPlace(tp.player(), OVERWORLD, open, BlockData.of("minecraft:stone")));
                assertFalse(protection.canPlace(tp.player(), OVERWORLD, guarded, BlockData.of("minecraft:stone")).allowed());
                assertEquals(ProtectionResult.Rule.BUILD_HEIGHT, protection.canBreak(tp.player(), OVERWORLD, new BlockPos(2, 4000, 2)).rule());
                return null;
            });
            assertEquals(List.of("normal true", "normal true"), log, "MONITOR 는 시험용 이벤트를 받지 않는다");

            server.execute("gamemode adventure Dana");
            server.tick(2);
            server.onRegion(open, () -> {
                assertEquals(ProtectionResult.Rule.GAME_MODE, protection.canBreak(tp.player(), OVERWORLD, open).rule());
                return null;
            });
        }
    }

    @Test
    void attackQueryDoesNotHurtAndReportsTheCanceller() {
        try (var server = FurnaceTestServer.builder().plugin(CounterPlugin.class).start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var events = server.api().events();
            boolean[] block = {false};
            List<String> cancellers = new ArrayList<>();
            events.subscribe(plugin, EntityDamageEvent.class, EventPriority.NORMAL, false, e -> e.setCancelled(block[0]));
            events.subscribe(plugin, EntityDamageEvent.class, EventPriority.MONITOR, false, e -> cancellers.add(e.cancelledBy()));
            TestPlayer tp = server.join("Dana");
            server.tick(2);
            server.awaitPlayersTicking();
            tp.sync();
            var at = tp.player().location();
            var pos = new BlockPos((int) Math.floor(at.x()), (int) Math.floor(at.y()), (int) Math.floor(at.z()));
            server.onRegion(pos, () -> {
                Entity pig = server.overworld().spawnEntityNow("minecraft:pig", new Location(OVERWORLD, at.x() + 1, at.y(), at.z(), 0, 0));
                var protection = server.api().protection();
                assertEquals(ProtectionResult.ALLOWED, protection.canAttack(tp.player(), pig));
                block[0] = true;
                assertEquals(new ProtectionResult(ProtectionResult.Rule.PLUGIN, plugin.name()), protection.canAttack(tp.player(), pig));
                assertEquals(ProtectionResult.Rule.INVULNERABLE, protection.canAttack(tp.player(), tp.player()).rule());
                return null;
            });
            assertTrue(cancellers.isEmpty(), "시험용 이벤트는 MONITOR 로 안 간다: " + cancellers);
        }
    }

    @Test
    void cancelledByIsClearedWhenUncancelled() {
        try (var server = FurnaceTestServer.builder().plugin(CounterPlugin.class).start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var events = server.api().events();
            events.subscribe(plugin, BlockBreakEvent.class, EventPriority.LOW, false, e -> e.setCancelled(true));
            var first = events.call(new BlockBreakEvent(OVERWORLD, new BlockPos(0, 0, 0), "minecraft:stone", null));
            assertEquals(plugin.name(), first.cancelledBy());
            events.subscribe(plugin, BlockBreakEvent.class, EventPriority.HIGH, false, e -> e.setCancelled(false));
            var second = events.call(new BlockBreakEvent(OVERWORLD, new BlockPos(0, 0, 0), "minecraft:stone", null));
            assertNull(second.cancelledBy());
        }
    }
}
