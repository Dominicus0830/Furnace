package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.DyeColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.TreeSpecies;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.util.Vector;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 화로·TNT·호퍼 수레와 열대어 Paper 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityMinecartFishMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("McFish");
        server.tick(3);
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

    <T extends Entity> void with(EntityType type, java.util.function.Consumer<T> body) {
        T e = spawn(type);
        try { owner(() -> { body.accept(e); return null; }); } finally { owner(() -> { e.remove(); return null; }); }
    }

    @Test
    void furnaceMinecart() {
        with(EntityType.FURNACE_MINECART, (org.bukkit.entity.minecart.PoweredMinecart m) -> {
            assertEquals(0, m.getFuel());
            m.setFuel(120);
            assertEquals(120, m.getFuel());
            assertThrows(IllegalArgumentException.class, () -> m.setFuel(-1));
            m.setPushX(0.25);
            m.setPushZ(-0.5);
            assertEquals(0.25, m.getPushX());
            assertEquals(-0.5, m.getPushZ());
        });
    }

    @Test
    void tntMinecart() {
        with(EntityType.TNT_MINECART, (org.bukkit.entity.minecart.ExplosiveMinecart m) -> {
            assertFalse(m.isIgnited());
            assertEquals(-1, m.getFuseTicks());
            m.ignite();
            assertTrue(m.isIgnited());
            assertEquals(80, m.getFuseTicks());
            m.setFuseTicks(33);
            assertEquals(33, m.getFuseTicks());
            assertThrows(IllegalArgumentException.class, () -> m.explode(6));
            assertThrows(IllegalArgumentException.class, () -> m.explode(-1));
            m.explode(0);
            assertTrue(m.isDead());
        });
    }

    @Test
    void hopperMinecart() {
        with(EntityType.HOPPER_MINECART, (org.bukkit.entity.minecart.HopperMinecart m) -> {
            assertTrue(m.isEnabled());
            m.setEnabled(false);
            assertFalse(m.isEnabled());
            assertThrows(UnsupportedOperationException.class, m::getPickupCooldown);
            assertThrows(UnsupportedOperationException.class, () -> m.setPickupCooldown(1));
        });
    }

    @Test
    void tropicalFish() {
        with(EntityType.TROPICAL_FISH, (TropicalFish f) -> {
            f.setBodyColor(DyeColor.RED);
            f.setPatternColor(DyeColor.BLUE);
            f.setPattern(TropicalFish.Pattern.BETTY);
            assertEquals(DyeColor.RED, f.getBodyColor());
            assertEquals(DyeColor.BLUE, f.getPatternColor());
            assertEquals(TropicalFish.Pattern.BETTY, f.getPattern());
            f.setPattern(TropicalFish.Pattern.KOB);
            assertEquals(DyeColor.RED, f.getBodyColor());
            assertEquals(TropicalFish.Pattern.KOB, f.getPattern());
        });
    }
}
