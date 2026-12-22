// 공유 값 저장소·속성 상한·청크 전송 상한·월드별 틱 속도·종료 코드·시드 해시 가리기·스폰 보호 우회 권한.
package org.domi.furnace.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.domi.furnace.api.entity.attribute.Attribute;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.test.sample.CounterPlugin;
import org.junit.jupiter.api.Test;

class ServerExtrasApiTest {

    private static FurnaceTestServer.Builder server() { return FurnaceTestServer.builder().plugin(CounterPlugin.class); }

    @Test
    void sharedDataIsOwnedByTheWriterAndClearedOnDisable() {
        try (var server = server().start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var other = new FurnacePlugin() {};
            var data = server.api().sharedData();
            data.put(plugin, "counter:kills", 1);
            data.update(plugin, "counter:kills", v -> (int) v + 1);
            assertEquals(2, data.get("counter:kills", Integer.class).orElseThrow());
            assertTrue(data.get("counter:kills", String.class).isEmpty());
            assertEquals(plugin.name(), data.owner("counter:kills").orElseThrow());
            assertThrows(IllegalStateException.class, () -> data.put(other, "counter:kills", 9));
            assertFalse(data.remove(other, "counter:kills"));
            assertThrows(IllegalArgumentException.class, () -> data.put(plugin, "nonamespace", 1));
            ((org.domi.furnace.server.plugin.PluginHost) server.api()).pluginsImpl().disable(plugin);
            assertTrue(data.keys().isEmpty());
        }
    }

    @Test
    void attributeLimitsOnlyRaiseAndReturnToVanilla() {
        try (var server = server().start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var limits = server.api().attributeLimits();
            var attribute = org.domi.furnace.server.attribute.Attribute.MAX_HEALTH;
            assertEquals(1024, attribute.sanitize(5000));
            limits.raise(plugin, Attribute.MAX_HEALTH, 10);   // 내릴 수는 없다
            assertEquals(1024, limits.max(Attribute.MAX_HEALTH));
            limits.raise(plugin, Attribute.MAX_HEALTH, 4000);
            assertEquals(4000, attribute.sanitize(5000));
            ((org.domi.furnace.server.plugin.PluginHost) server.api()).pluginsImpl().disable(plugin);
            assertEquals(1024, attribute.sanitize(5000));
        }
    }

    @Test
    void perWorldTickRateAndPlayerChunkLimit() {
        try (var server = server().start()) {
            TestPlayer tp = server.join("Dana");
            var world = server.overworld();
            assertEquals(20f, world.tickRate());
            world.setTickRate(5);
            assertEquals(5f, world.tickRate());
            assertEquals(200_000_000L, server.internals().world().tickNanos());
            assertEquals(20f, server.api().tickControl().rate());   // 서버 속도는 그대로
            world.resetTickRate();
            assertEquals(20f, world.tickRate());
            assertThrows(IllegalArgumentException.class, () -> world.setTickRate(0));
            var player = server.api().player("Dana");
            player.setChunkSendLimit(1);
            assertEquals(1, player.chunkSendLimit());
            assertEquals(1, server.internals().playerByName("Dana").capChunkBudget(64));
            player.setChunkSendLimit(0);
            assertEquals(64, server.internals().playerByName("Dana").capChunkBudget(64));
        }
    }

    @Test
    void exitCodeHiddenSeedAndSpawnBypass() throws Exception {
        try (var server = server().seed(1234L).start()) {
            var plugin = server.plugin(CounterPlugin.class);
            var core = server.internals();
            var exit = new CompletableFuture<Integer>();
            core.onHalt(exit::complete);
            assertThrows(IllegalArgumentException.class, () -> server.api().shutdown(300));

            var world = core.world();
            long real = core.clientHashedSeed(world);
            assertEquals(core.biomeZoomSeed(world), real);
            core.hideHashedSeed(true);
            assertNotEquals(real, core.clientHashedSeed(world));
            assertEquals(core.clientHashedSeed(world), core.clientHashedSeed(world));

            server.join("Admin");
            server.execute("op Admin");
            server.join("Dana");
            var dana = core.playerByName("Dana");
            var spawn = world.defaultSpawn();
            assertTrue(core.isUnderSpawnProtection(spawn.x(), spawn.z(), dana));
            server.api().player("Dana").addAttachment(plugin).setPermission("furnace.spawnprotection.bypass", true);
            assertFalse(core.isUnderSpawnProtection(spawn.x(), spawn.z(), dana));

            server.api().shutdown(3);
            assertEquals(3, exit.get(10, TimeUnit.SECONDS));
        }
    }
}
