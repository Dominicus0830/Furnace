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

/** 양동이(MobMiscable) Paper 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityMobMiscMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("MobMisc");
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
    void ambientSound() {
        with(EntityType.COW, (Cow c) -> assertEquals(org.bukkit.Sound.ENTITY_COW_AMBIENT, c.getAmbientSound()));
        with(EntityType.PIG, (Pig p) -> assertEquals(org.bukkit.Sound.ENTITY_PIG_AMBIENT, p.getAmbientSound()));
        with(EntityType.ARMOR_STAND, (ArmorStand a) -> { /* 몹이 아님 */ });
    }

    @Test
    @SuppressWarnings("deprecation")
    void pickupRule() {
        with(EntityType.ARROW, (Arrow a) -> {
            a.setPickupStatus(AbstractArrow.PickupStatus.CREATIVE_ONLY);
            assertEquals(AbstractArrow.PickupRule.CREATIVE_ONLY, a.getPickupRule());
            a.setPickupRule(AbstractArrow.PickupRule.DISALLOWED);
            assertEquals(AbstractArrow.PickupStatus.DISALLOWED, a.getPickupStatus());
        });
    }
}
