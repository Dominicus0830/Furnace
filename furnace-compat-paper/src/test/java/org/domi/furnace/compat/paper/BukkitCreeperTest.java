package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import com.destroystokyo.paper.event.entity.CreeperIgniteEvent;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreeperPowerEvent;
import org.bukkit.event.entity.ExplosionPrimeEvent;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Paper Creeper 멤버·CreeperPowerEvent·CreeperIgniteEvent·ExplosionPrimeEvent, Explosive 세기·불(TNT). */
class BukkitCreeperTest {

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
    void creeperMembersAndEvents() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Boom");
            server.tick(3);
            List<String> log = new CopyOnWriteArrayList<>();
            boolean[] cancelPower = {true}, cancelIgnite = {true}, cancelPrime = {true};
            listen(new Listener() {
                @EventHandler
                public void on(CreeperPowerEvent e) {
                    log.add("power:" + e.getCause() + ":" + (e.getLightning() != null));
                    e.setCancelled(cancelPower[0]);
                }

                @EventHandler
                public void on(CreeperIgniteEvent e) {
                    log.add("ignite:" + e.isIgnited());
                    e.setCancelled(cancelIgnite[0]);
                }

                @EventHandler
                public void on(ExplosionPrimeEvent e) {
                    log.add("prime:" + e.getEntityType() + ":" + e.getRadius() + ":" + e.getFire());
                    e.setCancelled(cancelPrime[0]);
                }
            });
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            Creeper c = server.onRegion(pos, () -> {
                Creeper cr = (Creeper) world.spawnEntity(new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5), EntityType.CREEPER);
                cr.setAware(false);
                return cr;
            });
            server.onRegion(pos, () -> {
                assertFalse(c.isPowered());
                assertEquals(30, c.getMaxFuseTicks());
                assertEquals(0, c.getFuseTicks());
                assertEquals(3, c.getExplosionRadius());
                assertFalse(c.isIgnited());
                assertNull(c.getIgniter());
                assertThrows(IllegalArgumentException.class, () -> c.setMaxFuseTicks(-1));
                assertThrows(IllegalArgumentException.class, () -> c.setFuseTicks(31));
                assertThrows(IllegalArgumentException.class, () -> c.setExplosionRadius(-1));
                c.setMaxFuseTicks(40);
                c.setFuseTicks(35);
                c.setExplosionRadius(5);
                assertEquals(40, c.getMaxFuseTicks());
                assertEquals(35, c.getFuseTicks());
                assertEquals(5, c.getExplosionRadius());
                c.setFuseTicks(0);
                // 충전: 취소하면 그대로, 아니면 바뀐다
                c.setPowered(true);
                assertFalse(c.isPowered(), "취소한 CreeperPowerEvent");
                cancelPower[0] = false;
                c.setPowered(true);
                assertTrue(c.isPowered());
                c.setPowered(false);
                assertFalse(c.isPowered());
                // 점화: 취소하면 그대로, 같은 값이면 이벤트 없음
                c.ignite();
                assertFalse(c.isIgnited(), "취소한 CreeperIgniteEvent");
                cancelIgnite[0] = false;
                c.setIgnited(true);
                assertTrue(c.isIgnited());
                c.setIgnited(true);
                return null;
            });
            assertEquals(List.of("power:SET_ON:false", "power:SET_ON:false", "power:SET_OFF:false", "ignite:true", "ignite:true"), log);
            log.clear();
            // 점화한 엔티티: 이미 점화돼 이벤트는 없지만 점화한 쪽은 남는다
            LivingEntity cow = server.onRegion(pos, () -> (LivingEntity) world.spawnEntity(new Location(world, pos.x() + 3.5, pos.y(), pos.z() + 0.5), EntityType.COW));
            server.onRegion(pos, () -> {
                c.ignite(cow);
                assertEquals(cow.getUniqueId(), c.getIgniter().getUniqueId());
                assertThrows(NullPointerException.class, () -> c.ignite(null));
                // 터지기 직전 이벤트를 취소하면 도화선과 점화가 꺼지고 크리퍼는 남는다
                c.setFuseTicks(20);
                c.explode();
                assertTrue(c.isValid());
                assertEquals(0, c.getFuseTicks());
                assertFalse(c.isIgnited());
                return null;
            });
            assertEquals(List.of("prime:CREEPER:5.0:false"), log, "취소 뒤 점화 끄기는 이벤트 없이(Paper explodeCreeper)");
            log.clear();
            cancelPrime[0] = false;
            server.onRegion(pos, () -> {
                c.setPowered(true);
                c.explode();
                return null;
            });
            server.tick(2);
            assertEquals(List.of("power:SET_ON:false", "prime:CREEPER:10.0:false"), log, "충전 크리퍼는 두 배");
            assertFalse(server.onRegion(pos, c::isValid), "터진 크리퍼는 사라진다");
        }
    }

    @Test
    void tntYieldAndIncendiary() throws Exception {
        try (FurnaceTestServer server = start()) {
            TestPlayer tp = server.join("Tnt");
            server.tick(3);
            List<String> log = new CopyOnWriteArrayList<>();
            listen(new Listener() {
                @EventHandler
                public void on(ExplosionPrimeEvent e) {
                    log.add(e.getEntityType() + ":" + e.getRadius() + ":" + e.getFire());
                    e.setCancelled(true);
                }
            });
            var l = tp.player().location();
            BlockPos pos = new BlockPos((int) Math.floor(l.x()) + 12, -50, (int) Math.floor(l.z()));
            server.loadChunk(pos.chunkX(), pos.chunkZ());
            var world = Compat.world(server.overworld());
            TNTPrimed t = server.onRegion(pos, () -> (TNTPrimed) world.spawnEntity(new Location(world, pos.x() + 0.5, pos.y(), pos.z() + 0.5), EntityType.PRIMED_TNT));
            server.onRegion(pos, () -> {
                assertEquals(4.0F, t.getYield());
                assertFalse(t.isIncendiary());
                t.setYield(2.5F);
                t.setIsIncendiary(true);
                assertEquals(2.5F, t.getYield());
                assertTrue(t.isIncendiary());
                return null;
            });
            long until = System.nanoTime() + 30_000_000_000L;
            while (log.isEmpty() && System.nanoTime() < until) {
                server.tick();
                java.util.concurrent.locks.LockSupport.parkNanos(2_000_000L);
            }
            assertEquals(List.of("TNT:2.5:true"), log, "TNT 는 yield·isIncendiary 로 ExplosionPrimeEvent");
            server.tick(2);
            assertFalse(server.onRegion(pos, t::isValid), "취소해도 TNT 는 사라진다(Paper)");
        }
    }
}
