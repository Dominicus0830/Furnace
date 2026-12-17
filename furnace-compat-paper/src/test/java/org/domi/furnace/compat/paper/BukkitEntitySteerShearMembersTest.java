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

/** 안장·가속(Steerable)·깎기(Shearable)·양 색 Paper 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntitySteerShearMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("SteerShear");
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
    void steerable() {
        with(EntityType.PIG, (Pig p) -> {
            assertFalse(p.hasSaddle());
            p.setSaddle(true);
            assertTrue(p.hasSaddle());
            assertEquals(Material.CARROT_ON_A_STICK, p.getSteerMaterial());
            assertEquals(0, p.getBoostTicks());
            assertEquals(0, p.getCurrentBoostTicks());
            assertThrows(IllegalArgumentException.class, () -> p.setBoostTicks(-1));
            p.setBoostTicks(200);
            assertEquals(200, p.getBoostTicks());
            assertEquals(0, p.getCurrentBoostTicks());
            p.setCurrentBoostTicks(50);
            assertEquals(50, p.getCurrentBoostTicks());
            assertThrows(IllegalArgumentException.class, () -> p.setCurrentBoostTicks(201));
            p.setSaddle(false);
            assertFalse(p.hasSaddle());
        });
        with(EntityType.STRIDER, (Strider s) -> {
            s.setSaddle(true);
            assertTrue(s.hasSaddle());
            assertEquals(Material.WARPED_FUNGUS_ON_A_STICK, s.getSteerMaterial());
            s.setBoostTicks(100);
            assertEquals(100, s.getBoostTicks());
        });
    }

    @Test
    void sheep() {
        with(EntityType.SHEEP, (Sheep s) -> {
            s.setColor(DyeColor.BLUE);
            assertEquals(DyeColor.BLUE, s.getColor());
            assertFalse(s.isSheared());
            assertTrue(s.readyToBeSheared() || s.isAdult() == false);
            s.setSheared(true);
            assertTrue(s.isSheared());
            assertEquals(DyeColor.BLUE, s.getColor());
            assertFalse(s.readyToBeSheared());
            s.setSheared(false);
            if (s.readyToBeSheared()) {
                s.shear();
                assertTrue(s.isSheared());
            }
        });
    }

    @Test
    void boggedAndSnowman() {
        with(EntityType.BOGGED, (Bogged b) -> {
            assertFalse(b.isSheared());
            assertTrue(b.readyToBeSheared());
            b.shear();
            assertTrue(b.isSheared());
            assertFalse(b.readyToBeSheared());
        });
        with(EntityType.SNOW_GOLEM, (Snowman s) -> {
            assertTrue(s.readyToBeSheared());
            s.shear(net.kyori.adventure.sound.Sound.Source.NEUTRAL);
            assertFalse(s.readyToBeSheared());
        });
    }
}
