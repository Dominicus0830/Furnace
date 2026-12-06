package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent.RegainReason;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper LivingEntity.heal 의 EntityRegainHealthEvent: 까닭·빠른 회복이 오고, 취소·바꾼 양이 체력에 남는다. Bukkit heal 도 같은 길. */
class BukkitRegainHealthTest {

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

    @Test
    void mobHealReasonsAmountAndCancel() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Hale");
            server.tick(3);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void on(EntityRegainHealthEvent e) {
                    if (e.getEntity() instanceof Player) return;
                    log.add(e.getRegainReason() + ":" + e.getAmount() + ":" + e.isFastRegen());
                    if (e.getRegainReason() == RegainReason.CUSTOM) e.setAmount(5);
                    if (e.getRegainReason() == RegainReason.MAGIC) e.setCancelled(true);
                }
            });
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 3, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            LivingEntity s = server.onRegion(pos, () -> (LivingEntity) world.spawnEntity(new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5), EntityType.SKELETON));
            server.onRegion(pos, () -> {
                s.setHealth(10);
                s.heal(2);
                assertEquals(15.0, s.getHealth(), 1e-6, "처리기가 바꾼 양 5");
                s.heal(3, RegainReason.MAGIC);
                assertEquals(15.0, s.getHealth(), 1e-6, "취소하면 회복하지 않는다");
                return null;
            });
            assertEquals(List.of("CUSTOM:2.0:false", "MAGIC:3.0:false"), log);
            log.clear();
            // 언데드(스켈레톤)는 재생을 못 받는다(바닐라) — 소로
            LivingEntity cow = server.onRegion(pos, () -> (LivingEntity) world.spawnEntity(new Location(world, pos.x() + 1.5, pos.y(), pos.z() + 0.5), EntityType.COW));
            server.onRegion(pos, () -> {
                cow.setHealth(5);
                cow.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 3));
                return null;
            });
            for (int i = 0; i < 40 && log.isEmpty(); i++) server.tick();
            assertTrue(!log.isEmpty() && log.get(0).equals("MAGIC_REGEN:1.0:false"), log.toString());
        }
    }

    @Test
    void playerSatiatedFastRegen() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Sate");
            server.tick(3);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void on(EntityRegainHealthEvent e) {
                    if (e.getEntity() instanceof Player) log.add(e.getRegainReason() + ":" + e.isFastRegen());
                }
            });
            Player p = Compat.player(tp.player());
            long until = System.nanoTime() + 30_000_000_000L;
            while (p.getTicksLived() <= 61 && System.nanoTime() < until) {
                server.tick();
                java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L);
            }
            p.damage(4);
            until = System.nanoTime() + 30_000_000_000L;
            while (log.isEmpty() && System.nanoTime() < until) {
                server.tick();
                java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L);
            }
            assertEquals("SATIATED:true", log.isEmpty() ? "none" : log.get(0), "배고픔 20·포화가 있으면 빠른 회복(Paper FoodData)");
        }
    }
}
