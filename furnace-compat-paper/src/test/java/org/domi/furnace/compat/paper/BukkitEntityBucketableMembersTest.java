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

/** 양동이(Bucketable) Paper 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityBucketableMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("Bucket");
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
    void fishAndAxolotl() {
        with(EntityType.COD, (Cod c) -> {
            assertFalse(c.isFromBucket());
            c.setFromBucket(true);
            assertTrue(c.isFromBucket());
            assertEquals(Material.COD_BUCKET, c.getBaseBucketItem().getType());
            assertEquals(org.bukkit.Sound.ITEM_BUCKET_FILL_FISH, c.getPickupSound());
        });
        with(EntityType.AXOLOTL, (Axolotl a) -> {
            assertFalse(a.isFromBucket());
            a.setFromBucket(true);
            assertTrue(a.isFromBucket());
            assertEquals(Material.AXOLOTL_BUCKET, a.getBaseBucketItem().getType());
            assertEquals(org.bukkit.Sound.ITEM_BUCKET_FILL_AXOLOTL, a.getPickupSound());
        });
        with(EntityType.TADPOLE, (Tadpole t) -> {
            t.setFromBucket(true);
            assertTrue(t.isFromBucket());
            assertEquals(Material.TADPOLE_BUCKET, t.getBaseBucketItem().getType());
        });
    }
}
