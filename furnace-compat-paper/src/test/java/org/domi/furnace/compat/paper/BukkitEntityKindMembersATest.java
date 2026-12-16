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

    @Test
    void secondBatchRoundTrip() {
        Vex vex = spawn(EntityType.VEX);
        Ravager ravager = spawn(EntityType.RAVAGER);
        Goat goat = spawn(EntityType.GOAT);
        Hoglin hoglin = spawn(EntityType.HOGLIN);
        Piglin piglin = spawn(EntityType.PIGLIN);
        Witch witch = spawn(EntityType.WITCH);
        Phantom phantom = spawn(EntityType.PHANTOM);
        Turtle turtle = spawn(EntityType.TURTLE);
        Dolphin dolphin = spawn(EntityType.DOLPHIN);
        try {
            owner(() -> {
                vex.setCharging(true);
                assertTrue(vex.isCharging());
                assertFalse(vex.hasLimitedLifetime());
                vex.setLimitedLifetimeTicks(200);
                vex.setLimitedLifetime(true);
                assertTrue(vex.hasLimitedLife());
                assertEquals(200, vex.getLimitedLifetimeTicks());
                vex.setLifeTicks(-5);
                assertFalse(vex.hasLimitedLife());
                vex.setBound(new Location(world, origin.x() + 2, origin.y() + 1, origin.z() + 2));
                assertEquals(origin.x() + 2, vex.getBound().getBlockX());
                vex.setBound(null);
                assertNull(vex.getBound());
                vex.setSummoner(ravager);
                assertEquals(ravager.getUniqueId(), vex.getSummoner().getUniqueId());
                vex.setSummoner(null);
                assertNull(vex.getSummoner());

                ravager.setAttackTicks(3);
                ravager.setRoarTicks(4);
                ravager.setStunnedTicks(5);
                assertEquals(3, ravager.getAttackTicks());
                assertEquals(4, ravager.getRoarTicks());
                assertEquals(5, ravager.getStunnedTicks());

                goat.setLeftHorn(false);
                goat.setRightHorn(false);
                assertFalse(goat.hasLeftHorn());
                assertFalse(goat.hasRightHorn());
                goat.setScreaming(true);
                assertTrue(goat.isScreaming());

                hoglin.setImmuneToZombification(true);
                assertTrue(hoglin.isImmuneToZombification());
                assertFalse(hoglin.isConverting());
                assertThrows(IllegalStateException.class, hoglin::getConversionTime);
                hoglin.setIsAbleToBeHunted(true);
                assertTrue(hoglin.isAbleToBeHunted());
                hoglin.setImmuneToZombification(false);
                hoglin.setConversionTime(-1);
                assertFalse(hoglin.isImmuneToZombification());

                piglin.setImmuneToZombification(true);
                assertTrue(piglin.isImmuneToZombification());
                piglin.setBaby(true);
                assertTrue(piglin.isBaby());

                assertFalse(witch.isDrinkingPotion());
                witch.setPotionUseTimeLeft(11);
                assertEquals(11, witch.getPotionUseTimeLeft());
                assertThrows(IllegalArgumentException.class, () -> witch.setDrinkingPotion(new org.bukkit.inventory.ItemStack(org.bukkit.Material.STONE)));
                witch.setDrinkingPotion(new org.bukkit.inventory.ItemStack(org.bukkit.Material.POTION));
                assertTrue(witch.isDrinkingPotion());
                assertEquals(org.bukkit.Material.POTION, witch.getDrinkingPotion().getType());

                phantom.setSize(5);
                assertEquals(5, phantom.getSize());
                assertTrue(phantom.shouldBurnInDay());
                phantom.setShouldBurnInDay(false);
                assertFalse(phantom.shouldBurnInDay());
                assertNull(phantom.getSpawningEntity());
                phantom.setAnchorLocation(new Location(world, origin.x() + 7, origin.y() + 8, origin.z() + 9));
                assertEquals(origin.y() + 8, phantom.getAnchorLocation().getBlockY());
                assertThrows(IllegalArgumentException.class, () -> phantom.setAnchorLocation(null));

                turtle.setHasEgg(true);
                assertTrue(turtle.hasEgg());
                turtle.setHome(new Location(world, origin.x() + 4, origin.y(), origin.z() + 5));
                assertEquals(origin.x() + 4, turtle.getHome().getBlockX());
                assertFalse(turtle.isLayingEgg());
                assertFalse(turtle.isDigging());

                dolphin.setMoistness(77);
                assertEquals(77, dolphin.getMoistness());
                dolphin.setHasFish(true);
                assertTrue(dolphin.hasFish());
                dolphin.setTreasureLocation(new Location(world, origin.x() + 6, origin.y(), origin.z() + 1));
                assertEquals(origin.x() + 6, dolphin.getTreasureLocation().getBlockX());
                return null;
            });
        } finally {
            owner(() -> { for (Entity e : new Entity[] {vex, ravager, goat, hoglin, piglin, witch, phantom, turtle, dolphin}) e.remove(); return null; });
        }
    }
}
