package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 엔티티 종류별 Paper 멤버 A묶음(슬라임·올챙이·액솔로틀·박쥐·스켈레톤·셜커) 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityKindMembersATest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("KindA");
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

    @Test
    void firstBatchRoundTrip() {
        Slime slime = spawn(EntityType.SLIME);
        Tadpole tadpole = spawn(EntityType.TADPOLE);
        Axolotl axolotl = spawn(EntityType.AXOLOTL);
        Bat bat = spawn(EntityType.BAT);
        Skeleton skeleton = spawn(EntityType.SKELETON);
        Stray stray = spawn(EntityType.STRAY);
        Shulker shulker = spawn(EntityType.SHULKER);
        try {
            owner(() -> {
                slime.setSize(4);
                assertEquals(4, slime.getSize());
                assertTrue(slime.canWander());
                slime.setWander(false);
                assertFalse(slime.canWander());

                tadpole.setAge(55);
                assertEquals(55, tadpole.getAge());
                assertFalse(tadpole.getAgeLock());
                tadpole.setAgeLock(true);
                assertTrue(tadpole.getAgeLock());

                assertFalse(axolotl.isPlayingDead());
                axolotl.setPlayingDead(true);
                assertTrue(axolotl.isPlayingDead());
                for (Axolotl.Variant v : Axolotl.Variant.values()) {
                    axolotl.setVariant(v);
                    assertEquals(v, axolotl.getVariant());
                }
                assertThrows(IllegalArgumentException.class, () -> axolotl.setVariant(null));

                bat.setAwake(true);
                assertTrue(bat.isAwake());
                bat.setAwake(false);
                assertFalse(bat.isAwake());
                bat.setTargetLocation(new Location(world, origin.x() + 3, origin.y() + 2, origin.z() + 4));
                Location t = bat.getTargetLocation();
                assertEquals(origin.x() + 3, t.getBlockX());
                assertEquals(origin.y() + 2, t.getBlockY());
                bat.setTargetLocation(null);
                assertNull(bat.getTargetLocation());

                assertTrue(skeleton.shouldBurnInDay());
                skeleton.setShouldBurnInDay(false);
                assertFalse(skeleton.shouldBurnInDay());
                assertEquals(Skeleton.SkeletonType.NORMAL, skeleton.getSkeletonType());
                assertEquals(Skeleton.SkeletonType.STRAY, stray.getSkeletonType());
                assertThrows(UnsupportedOperationException.class, () -> skeleton.setSkeletonType(Skeleton.SkeletonType.WITHER));
                assertFalse(skeleton.isConverting());
                assertThrows(IllegalStateException.class, skeleton::getConversionTime);
                skeleton.setConversionTime(100);
                assertTrue(skeleton.isConverting());
                assertEquals(100, skeleton.getConversionTime());
                skeleton.setConversionTime(-1);
                assertFalse(skeleton.isConverting());

                assertNull(shulker.getColor());
                shulker.setColor(org.bukkit.DyeColor.RED);
                assertEquals(org.bukkit.DyeColor.RED, shulker.getColor());
                shulker.setColor(null);
                assertNull(shulker.getColor());
                shulker.setPeek(0.5F);
                assertEquals(0.5F, shulker.getPeek(), 0.001F);
                assertThrows(IllegalArgumentException.class, () -> shulker.setPeek(1.5F));
                shulker.setAttachedFace(org.bukkit.block.BlockFace.EAST);
                assertEquals(org.bukkit.block.BlockFace.EAST, shulker.getAttachedFace());
                assertThrows(IllegalArgumentException.class, () -> shulker.setAttachedFace(org.bukkit.block.BlockFace.SELF));
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {slime, tadpole, axolotl, bat, skeleton, stray, shulker}) e.remove(); return null; });
        }
    }
}
