package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.entity.Player;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/**
 * 나간 플레이어의 CraftPlayer 를 어댑터 표가 붙들지 않는다. 표는 1024 를 넘을 때만 훑어서, 그 전에는 나간 사람마다 서버 플레이어(발전 과제·인벤토리 …,
 * 한 명에 약 0.7MB)가 통째로 남았다. 플러그인이 들고 있는 동안은 Paper 처럼 같은 객체다.
 */
class QuitReleasesCraftPlayerTest {

    private static boolean await(java.util.function.BooleanSupplier ok) throws InterruptedException {
        for (int i = 0; i < 100 && !ok.getAsBoolean(); i++) {
            System.gc();
            Thread.sleep(30);
        }
        return ok.getAsBoolean();
    }

    private static WeakReference<Player> joinAndQuit(FurnaceTestServer server, String name) {
        TestPlayer tp = server.join(name);
        server.tick(2);
        Player p = Compat.player(tp.player());
        assertNotNull(p);
        tp.close();
        server.tick(5);
        return new WeakReference<>(p);
    }

    @Test
    void quitPlayersAreCollected() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            List<WeakReference<Player>> gone = new ArrayList<>();
            for (int i = 0; i < 4; i++) gone.add(joinAndQuit(server, "Gone" + i));
            assertEquals(0, Compat.playerCacheSize(), "나간 사람의 칸이 표에 남아 있다");
            joinAndQuit(server, "Last");   // 서버가 마지막 접속 하나를 잠깐 들고 있을 수 있다
            assertTrue(await(() -> gone.stream().allMatch(r -> r.get() == null)), "나간 CraftPlayer 를 아직 붙들고 있다");
        }
    }

    /** 사람마다 다르게 그리는 지도 도구가 나간 사람을 붙들지 않고, 한 번만 그린 그림은 다시 들어와도 그대로다(Paper 와 같다). */
    @Test
    void mapViewKeepsThePictureButNotThePlayer() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var view = (org.bukkit.craftbukkit.map.CraftMapView) Bukkit.createMap(Bukkit.getWorlds().get(0));
            view.removeRenderer(view.getRenderers().get(0));
            var drawn = new java.util.HashSet<java.util.UUID>();
            view.addRenderer(new org.bukkit.map.MapRenderer(true) {
                @Override
                public void render(org.bukkit.map.MapView map, org.bukkit.map.MapCanvas canvas, Player player) {
                    if (drawn.add(player.getUniqueId())) canvas.setPixel(3, 4, org.bukkit.map.MapPalette.RED);
                }
            });
            WeakReference<Player> gone = lookAndQuit(server, view, "Viewer");
            joinAndQuit(server, "Last");
            assertTrue(await(() -> gone.get() == null), "지도 보기가 나간 사람을 붙들고 있다");
            TestPlayer again = server.join("Viewer");
            server.tick(2);
            var data = view.render((org.bukkit.craftbukkit.entity.CraftPlayer) Compat.player(again.player()));
            assertEquals(org.bukkit.map.MapPalette.RED, data.buffer[4 * 128 + 3], "다시 들어온 사람에게 그려 둔 그림이 보인다");
            assertEquals(1, drawn.size());
            again.close();
        }
    }

    private static WeakReference<Player> lookAndQuit(FurnaceTestServer server, org.bukkit.craftbukkit.map.CraftMapView view, String name) {
        TestPlayer tp = server.join(name);
        server.tick(2);
        Player p = Compat.player(tp.player());
        assertEquals(org.bukkit.map.MapPalette.RED, view.render((org.bukkit.craftbukkit.entity.CraftPlayer) p).buffer[4 * 128 + 3]);
        tp.close();
        server.tick(5);
        return new WeakReference<>(p);
    }

    /** 다시 읽은 플러그인의 메타데이터는 Paper 의 reload 처럼 떨어진다. */
    @Test
    void reloadDropsMetadataOfThePlugin() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(org.domi.furnace.compat.paper.fixtures.Jars.bukkit(
                java.nio.file.Files.createTempDirectory("meta").resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, java.util.Map.of(), org.domi.furnace.compat.paper.fixtures.RecorderPlugin.class)).start()) {
            var w = Bukkit.getWorlds().get(0);
            var plugin = Bukkit.getPluginManager().getPlugin("Recorder");
            w.setMetadata("lp", new org.bukkit.metadata.FixedMetadataValue(plugin, 1));
            w.getBlockAt(0, 100, 0).setMetadata("lp", new org.bukkit.metadata.FixedMetadataValue(plugin, 1));
            var done = server.api().plugins().reload("Recorder");
            server.tick(3);
            done.get(30, java.util.concurrent.TimeUnit.SECONDS);
            assertEquals(List.of(), w.getMetadata("lp"));
            assertEquals(List.of(), w.getBlockAt(0, 100, 0).getMetadata("lp"));
        }
    }

    /** 마지막 피해 이벤트는 맞은 쪽과 때린 쪽을 들고 있다 — 나간 사람은 그것 때문에 남지 않고, 다시 들어오면 비어 있다(Paper 도 접속마다 새 엔티티). */
    @Test
    void lastDamageDoesNotHoldGonePlayers() throws Exception {
        try (FurnaceTestServer server = withPlugin()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            List<WeakReference<Player>> gone = new ArrayList<>();
            for (int i = 0; i < 3; i++) gone.add(hurtAndQuit(server, "Hurt" + i));
            joinAndQuit(server, "Last");
            assertTrue(await(() -> gone.stream().allMatch(r -> r.get() == null)), "마지막 피해 기록이 나간 사람을 붙들고 있다");
            TestPlayer again = server.join("Hurt0");
            server.tick(2);
            assertEquals(null, Compat.player(again.player()).getLastDamageCause());
            again.close();
        }
    }

    private static WeakReference<Player> hurtAndQuit(FurnaceTestServer server, String name) {
        TestPlayer tp = server.join(name);
        server.tick(2);
        Player p = Compat.player(tp.player());
        server.api().events().call(new org.domi.furnace.api.event.entity.EntityDamageEvent(tp.player(), "minecraft:fall", 3f));
        assertSame(p, p.getLastDamageCause().getEntity());
        tp.close();
        server.tick(5);
        return new WeakReference<>(p);
    }

    /** 몹의 마지막 피해는 아무도 감싸개를 안 들고 있어도 몹이 사는 동안 남고, 몹이 사라지면 함께 거둬진다. */
    @Test
    void lastDamageLivesAsLongAsTheMob() throws Exception {
        try (FurnaceTestServer server = withPlugin()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Watcher");
            server.tick(3);
            var loc = tp.player().location();
            var at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
            server.loadChunk(at.chunkX(), at.chunkZ());
            java.util.UUID id = spawnAndHurt(server, at);
            WeakReference<Object> probe = new WeakReference<>(new Object());
            assertTrue(await(() -> probe.get() == null));
            assertNotNull(Compat.cachedEntity(id), "살아 있는 몹의 기록이 사라졌다");
            assertEquals(org.bukkit.event.entity.EntityDamageEvent.DamageCause.FALL, Compat.cachedEntity(id).getLastDamageCause().getCause());
            server.onRegion(at, () -> { Compat.cachedEntity(id).remove(); return null; });
            server.tick(3);
            assertTrue(await(() -> Compat.cachedEntity(id) == null), "사라진 몹을 마지막 피해 기록이 붙들고 있다");
            tp.close();
        }
    }

    private static java.util.UUID spawnAndHurt(FurnaceTestServer server, org.domi.furnace.api.world.BlockPos at) {
        var world = Compat.world(server.overworld());
        var cow = server.onRegion(at, () -> world.spawnEntity(new org.bukkit.Location(world, at.x() + 0.5, at.y(), at.z() + 0.5), org.bukkit.entity.EntityType.COW));
        server.api().events().call(new org.domi.furnace.api.event.entity.EntityDamageEvent(
                ((org.bukkit.craftbukkit.entity.CraftEntity) cow).furnaceHandle(), "minecraft:fall", 3f));
        return cow.getUniqueId();
    }

    /** 마지막 피해는 Bukkit 플러그인이 하나라도 켜져 있을 때 기록된다. */
    private static FurnaceTestServer withPlugin() throws Exception {
        return FurnaceTestServer.builder().failFast(false).pluginJar(org.domi.furnace.compat.paper.fixtures.Jars.bukkit(
                java.nio.file.Files.createTempDirectory("lastdmg").resolve("order.jar"), "plugin.yml", """
                name: Order
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.OrderPlugin
                api-version: '1.21'
                """, org.domi.furnace.compat.paper.fixtures.OrderPlugin.class)).start();
    }

    @Test
    void heldPlayerStaysTheSameObjectAfterQuit() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer tp = server.join("Held");
            server.tick(2);
            var handle = tp.player();
            Player p = Compat.player(handle);
            tp.close();
            server.tick(5);
            System.gc();
            assertSame(p, Compat.player(handle), "들고 있는 동안은 같은 객체다");
            assertSame(p, Compat.existingPlayer(handle));

            TestPlayer again = server.join("Held");   // 다시 들어오면 새 객체(Paper 도 접속마다 새 CraftPlayer)
            server.tick(2);
            Player now = Compat.player(again.player());
            assertNotSame(p, now);
            assertSame(now, Bukkit.getPlayer("Held"));
            assertSame(p, Compat.player(handle));
            again.close();
        }
    }
}
