package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 몹 공격 대상(Paper Mob#setTarget(target, reason, fireEvent)): 바닐라 AI 가 정한 대상은 Bukkit EntityTargetLivingEntityEvent 로 까닭과 함께 오고,
 * 취소·바꾼 대상이 몹에 그대로 남는다. Bukkit Mob#setTarget 은 Paper 처럼 이벤트 없이 바꾼다.
 */
class MobTargetBukkitTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private FurnaceTestServer start() throws Exception {
        Path jar = Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
        return FurnaceTestServer.builder().failFast(false).pluginJar(jar).start();
    }

    private static void listen(Listener l) { Bukkit.getPluginManager().registerEvents(l, Bukkit.getPluginManager().getPlugin("Recorder")); }

    private static BlockPos at(TestPlayer tp) {
        var loc = tp.player().location();
        return new BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
    }

    // 대상 찾기 목표는 틱마다 1/10 확률로 돈다(바닐라 randomInterval 10) — 40틱이면 약 1.5% 로 한 번도 안 돌아 간헐 실패, 200틱까지 기다린다.
    private static Mob spawnZombie(FurnaceTestServer server, BlockPos pos, Location loc) {
        return server.onRegion(pos, () -> (Mob) loc.getWorld().spawnEntity(loc, EntityType.ZOMBIE));
    }

    /** 좀비가 가장 가까운 플레이어를 노리면 CLOSEST_PLAYER — 취소하면 대상이 남지 않는다. Bukkit setTarget 은 이벤트 없이 바뀐다. */
    @Test
    void vanillaAiTargetComesWithReasonAndCancelSticks() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(3);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void on(EntityTargetEvent e) {
                    log.add(e.getClass().getSimpleName() + ":" + e.getReason() + ":" + (e.getTarget() == null ? "null" : e.getTarget().getName()));
                    if (e.getReason() == EntityTargetEvent.TargetReason.CLOSEST_PLAYER) e.setCancelled(true);
                }
            });
            BlockPos pos = at(tp);
            Player dana = Bukkit.getPlayerExact("Dana");
            Location loc = dana.getLocation().add(3, 0, 0);
            Mob zombie = spawnZombie(server, pos, loc);
            for (int i = 0; i < 200 && log.isEmpty(); i++) server.tick();
            assertTrue(log.contains("EntityTargetLivingEntityEvent:CLOSEST_PLAYER:Dana"), log.toString());
            assertNull(server.onRegion(pos, zombie::getTarget), "취소한 대상은 남지 않는다");

            int before = log.size();
            server.onRegion(pos, () -> {
                zombie.setTarget(dana);
                return null;
            });
            assertSame(dana, server.onRegion(pos, zombie::getTarget));
            assertEquals(before, log.size(), "Bukkit Mob#setTarget 은 이벤트를 내지 않는다(Paper)");
        }
    }

    /** 처리기가 바꾼 대상(살아 있는 것)이 몹에 남는다. */
    @Test
    void listenerCanRedirectTarget() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Dana");
            server.tick(3);
            BlockPos pos = at(tp);
            Player dana = Bukkit.getPlayerExact("Dana");
            Mob zombie = spawnZombie(server, pos, dana.getLocation().add(3, 0, 0));
            Mob other = spawnZombie(server, pos, dana.getLocation().add(-3, 0, 0));
            listen(new Listener() {
                @EventHandler
                public void on(EntityTargetLivingEntityEvent e) {
                    if (e.getEntity().equals(zombie) && e.getTarget() != null) e.setTarget(other);
                    if (e.getEntity().equals(other)) e.setCancelled(true);
                }
            });
            for (int i = 0; i < 200 && server.onRegion(pos, zombie::getTarget) == null; i++) server.tick();
            assertSame(other, server.onRegion(pos, zombie::getTarget));
        }
    }
}
