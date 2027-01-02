package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.AreaEffectCloud;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** Paper 1.21.1 AreaEffectCloud: 반경·지속·대기·재적용 간격 읽고 쓰기(바닐라 기본값, 반경은 0~32 로 자름). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitAreaEffectCloudTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Cloud");
        server.tick(3);
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @Test
    void numbersReadAndWrite() {
        var e = owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.AREA_EFFECT_CLOUD));
        AreaEffectCloud c = assertInstanceOf(AreaEffectCloud.class, e);
        try {
            owner(() -> {
                assertEquals(3.0F, c.getRadius());
                assertEquals(-1, c.getDuration());   // 1.21.5~: 새 구름의 기본 지속 시간은 무한(-1)
                assertEquals(20, c.getWaitTime());
                assertEquals(20, c.getReapplicationDelay());
                assertEquals(0, c.getDurationOnUse());
                assertEquals(0.0F, c.getRadiusOnUse());
                assertEquals(0.0F, c.getRadiusPerTick());
                c.setRadius(5.5F);
                c.setDuration(100);
                c.setWaitTime(7);
                c.setReapplicationDelay(9);
                c.setDurationOnUse(-3);
                c.setRadiusOnUse(-0.5F);
                c.setRadiusPerTick(-0.01F);
                assertEquals(5.5F, c.getRadius());
                assertEquals(100, c.getDuration());
                assertEquals(7, c.getWaitTime());
                assertEquals(9, c.getReapplicationDelay());
                assertEquals(-3, c.getDurationOnUse());
                assertEquals(-0.5F, c.getRadiusOnUse());
                assertEquals(-0.01F, c.getRadiusPerTick());
                c.setRadius(99F);
                assertEquals(32.0F, c.getRadius());
                c.setRadius(-4F);
                assertEquals(0.0F, c.getRadius());
                return null;
            });
        } finally {
            owner(() -> { c.remove(); return null; });
        }
    }

    @Test
    void potionContentsReadAndWrite() {
        var e = owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.AREA_EFFECT_CLOUD));
        AreaEffectCloud c = assertInstanceOf(AreaEffectCloud.class, e);
        try {
            owner(() -> {
                assertNull(c.getBasePotionType());
                assertEquals(new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.WATER), c.getBasePotionData());
                assertFalse(c.hasCustomEffects());
                var speed = new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 100, 1);
                assertTrue(c.addCustomEffect(speed, false));
                assertFalse(c.addCustomEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 50, 0), false));
                assertTrue(c.addCustomEffect(new org.bukkit.potion.PotionEffect(org.bukkit.potion.PotionEffectType.SPEED, 50, 0), true));
                assertEquals(50, c.getCustomEffects().get(0).getDuration());
                assertTrue(c.hasCustomEffect(org.bukkit.potion.PotionEffectType.SPEED));
                assertFalse(c.removeCustomEffect(org.bukkit.potion.PotionEffectType.SLOWNESS));
                assertTrue(c.removeCustomEffect(org.bukkit.potion.PotionEffectType.SPEED));
                assertFalse(c.hasCustomEffects());
                c.setBasePotionData(new org.bukkit.potion.PotionData(org.bukkit.potion.PotionType.SWIFTNESS, false, true));
                assertEquals(org.bukkit.potion.PotionType.STRONG_SWIFTNESS, c.getBasePotionType());
                assertTrue(c.getBasePotionData().isUpgraded());
                c.setBasePotionType(null);
                assertNull(c.getBasePotionType());
                c.setColor(org.bukkit.Color.fromRGB(0x123456));
                assertEquals(org.bukkit.Color.fromRGB(0x123456), c.getColor());
                c.addCustomEffect(speed, true);
                c.clearCustomEffects();
                assertFalse(c.hasCustomEffects());
                return null;
            });
        } finally {
            owner(() -> { c.remove(); return null; });
        }
    }

    @Test
    void particleAndOwner() {
        var e = owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), EntityType.AREA_EFFECT_CLOUD));
        AreaEffectCloud c = assertInstanceOf(AreaEffectCloud.class, e);
        try {
            owner(() -> {
                assertEquals(org.bukkit.Particle.ENTITY_EFFECT, c.getParticle());
                c.setParticle(org.bukkit.Particle.FLAME);
                assertEquals(org.bukkit.Particle.FLAME, c.getParticle());
                c.setParticle(org.bukkit.Particle.DUST, new org.bukkit.Particle.DustOptions(org.bukkit.Color.RED, 2.0F));
                assertEquals(org.bukkit.Particle.DUST, c.getParticle());
                assertThrows(IllegalArgumentException.class, () -> c.setParticle(org.bukkit.Particle.DUST, null));
                assertNull(c.getOwnerUniqueId());
                assertNull(c.getSource());
                var id = java.util.UUID.randomUUID();
                c.setOwnerUniqueId(id);
                assertEquals(id, c.getOwnerUniqueId());
                assertNull(c.getSource());
                c.setSource(null);
                assertNull(c.getOwnerUniqueId());
                return null;
            });
            var player = Compat.player(tp.player());
            owner(() -> {
                c.setSource(player);
                assertEquals(player.getUniqueId(), c.getOwnerUniqueId());
                assertSame(player, c.getSource());
                return null;
            });
        } finally {
            owner(() -> { c.remove(); return null; });
        }
    }
}
