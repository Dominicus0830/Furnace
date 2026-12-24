package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** DamageSource·DamageType·DamageEffect API 와 damage(double, DamageSource). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitDamageSourceTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("DmgSrc");
        server.tick(3);
        server.awaitPlayersTicking();
        var loc = tp.player().location();
        origin = new BlockPos((int) Math.floor(loc.x()), -20, (int) Math.floor(loc.z()));
        server.loadChunk(origin.chunkX(), origin.chunkZ());
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    <T> T owner(Supplier<T> task) { return server.onRegion(origin, task); }

    @SuppressWarnings("unchecked")
    <T extends Entity> T spawn(EntityType type) {
        return (T) owner(() -> world.spawnEntity(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), type));
    }

    @Test
    void damageTypeRegistryAndConstants() {
        assertEquals(org.bukkit.damage.DamageType.FALL, Registry.DAMAGE_TYPE.get(org.bukkit.NamespacedKey.minecraft("fall")));
        var d = org.bukkit.damage.DamageType.PLAYER_ATTACK;
        assertEquals("player", d.getTranslationKey());
        assertEquals(org.bukkit.damage.DamageScaling.WHEN_CAUSED_BY_LIVING_NON_PLAYER, d.getDamageScaling());
        assertEquals(org.bukkit.damage.DamageEffect.HURT, d.getDamageEffect());
        assertEquals(org.bukkit.Sound.ENTITY_PLAYER_HURT, org.bukkit.damage.DamageEffect.HURT.getSound());
        assertEquals(org.bukkit.Sound.ENTITY_PLAYER_HURT_ON_FIRE, org.bukkit.damage.DamageEffect.BURNING.getSound());
        assertEquals(org.bukkit.damage.DeathMessageType.FALL_VARIANTS, org.bukkit.damage.DamageType.FALL.getDeathMessageType());
    }

    @Test
    void builderRules() {
        Cow cow = spawn(EntityType.COW);
        Zombie z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                assertThrows(IllegalArgumentException.class, () -> org.bukkit.damage.DamageSource.builder(null));
                assertThrows(IllegalArgumentException.class, () -> org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MOB_ATTACK).withCausingEntity(z).build());
                var direct = org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MOB_ATTACK).withCausingEntity(z).withDirectEntity(z).build();
                assertFalse(direct.isIndirect());
                assertTrue(direct.scalesWithDifficulty());
                assertEquals(0.1f, direct.getFoodExhaustion());
                var proj = org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.ARROW).withCausingEntity(z).withDirectEntity(cow).build();
                assertTrue(proj.isIndirect());
                var none = org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.GENERIC).build();
                assertFalse(none.scalesWithDifficulty());
                assertNull(none.getCausingEntity());
                assertNull(none.getDamageLocation());
                return null;
            });
        } finally {
            owner(() -> { cow.remove(); z.remove(); return null; });
        }
    }

    @Test
    void damageWithSource() {
        Cow cow = spawn(EntityType.COW);
        Zombie z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                double before = cow.getHealth();
                cow.damage(2.0, org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MOB_ATTACK).withCausingEntity(z).withDirectEntity(z).build());
                assertTrue(cow.getHealth() < before);
                assertThrows(IllegalArgumentException.class, () -> cow.damage(1.0, (org.bukkit.damage.DamageSource) null));
                return null;
            });
        } finally {
            owner(() -> { cow.remove(); z.remove(); return null; });
        }
    }
}
