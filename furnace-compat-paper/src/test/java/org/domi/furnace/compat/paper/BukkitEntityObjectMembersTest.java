package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 점화된 TNT·엔드 수정·엔더맨 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityObjectMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("ObjMem");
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
    void tnt() {
        TNTPrimed tnt = spawn(EntityType.TNT);
        Cow cow = spawn(EntityType.COW);
        Zombie z = spawn(EntityType.ZOMBIE);
        try {
            owner(() -> {
                assertEquals(80, tnt.getFuseTicks());
                tnt.setFuseTicks(33);
                assertEquals(33, tnt.getFuseTicks());
                assertEquals(Material.TNT, tnt.getBlockData().getMaterial());
                tnt.setBlockData(Material.STONE.createBlockData());
                assertEquals(Material.STONE, tnt.getBlockData().getMaterial());
                assertThrows(IllegalArgumentException.class, () -> tnt.setBlockData(null));
                assertNull(tnt.getSource());
                tnt.setSource(z);
                assertEquals(z.getUniqueId(), tnt.getSource().getUniqueId());
                tnt.setSource(tnt);   // 살아있는 엔티티가 아니면 없앤다
                assertNull(tnt.getSource());
                return null;
            });
        } finally {
            owner(() -> { tnt.remove(); cow.remove(); z.remove(); return null; });
        }
    }

    @Test
    void crystal() {
        EnderCrystal c = spawn(EntityType.END_CRYSTAL);
        try {
            owner(() -> {
                assertTrue(c.isShowingBottom());
                c.setShowingBottom(false);
                assertFalse(c.isShowingBottom());
                assertNull(c.getBeamTarget());
                Location t = new Location(world, origin.x() + 4, origin.y() + 2, origin.z() + 4);
                c.setBeamTarget(t);
                assertEquals(t.getBlockX(), c.getBeamTarget().getBlockX());
                assertEquals(t.getBlockY(), c.getBeamTarget().getBlockY());
                c.setBeamTarget(null);
                assertNull(c.getBeamTarget());
                return null;
            });
        } finally {
            owner(() -> { c.remove(); return null; });
        }
    }

    @Test
    void enderman() {
        Enderman e = spawn(EntityType.ENDERMAN);
        try {
            owner(() -> {
                assertEquals(Material.AIR, e.getCarriedMaterial().getItemType());
                e.setCarriedMaterial(new org.bukkit.material.MaterialData(Material.DIRT));
                assertEquals(Material.DIRT, e.getCarriedMaterial().getItemType());
                assertEquals(Material.DIRT, e.getCarriedBlock().getMaterial());
                return null;
            });
        } finally {
            owner(() -> { e.remove(); return null; });
        }
    }

    @Test
    void eyeOfEnder() {
        EnderSignal eye = spawn(EntityType.EYE_OF_ENDER);
        try {
            owner(() -> {
                assertEquals(Material.ENDER_EYE, eye.getItem().getType());
                eye.setItem(new org.bukkit.inventory.ItemStack(Material.DIAMOND));
                assertEquals(Material.DIAMOND, eye.getItem().getType());
                eye.setItem(null);
                assertEquals(Material.ENDER_EYE, eye.getItem().getType());
                eye.setDespawnTimer(17);
                assertEquals(17, eye.getDespawnTimer());
                eye.setDropItem(true);
                assertTrue(eye.getDropItem());
                Location t = new Location(world, origin.x() + 5, origin.y() + 1, origin.z() + 3);
                eye.setTargetLocation(t, false);   // 수명·떨어뜨림은 그대로
                assertEquals(17, eye.getDespawnTimer());
                assertTrue(eye.getDropItem());
                assertEquals(t.getX(), eye.getTargetLocation().getX());
                assertEquals(t.getY(), eye.getTargetLocation().getY());
                eye.setTargetLocation(t);   // 수명 0 으로
                assertEquals(0, eye.getDespawnTimer());
                return null;
            });
        } finally {
            owner(() -> { eye.remove(); return null; });
        }
    }

    @Test
    void droppedItem() {
        Item item = owner(() -> world.dropItem(new Location(world, origin.x() + 0.5, origin.y(), origin.z() + 0.5), new org.bukkit.inventory.ItemStack(Material.STONE, 1)));
        try {
            owner(() -> {
                item.setItemStack(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3));
                assertEquals(Material.DIAMOND, item.getItemStack().getType());
                assertEquals(3, item.getItemStack().getAmount());
                item.getItemStack().setAmount(7);   // 살아있는 거울
                assertEquals(7, item.getItemStack().getAmount());
                item.setPickupDelay(100000);
                assertEquals(32767, item.getPickupDelay());
                assertFalse(item.canPlayerPickup());
                item.setCanPlayerPickup(true);
                assertEquals(0, item.getPickupDelay());
                assertTrue(item.canMobPickup());
                item.setCanMobPickup(false);
                assertFalse(item.canMobPickup());
                assertFalse(item.isUnlimitedLifetime());
                item.setUnlimitedLifetime(true);
                assertTrue(item.isUnlimitedLifetime());
                assertFalse(item.willAge());
                item.setWillAge(true);
                assertTrue(item.willAge());
                item.setWillAge(false);
                assertFalse(item.willAge());
                java.util.UUID id = java.util.UUID.randomUUID();
                assertNull(item.getOwner());
                item.setOwner(id);
                assertEquals(id, item.getOwner());
                item.setThrower(id);
                assertEquals(id, item.getThrower());
                assertEquals(5, item.getHealth());
                item.setHealth(2);
                assertEquals(2, item.getHealth());
                item.setHealth(0);
                assertFalse(item.isValid());
                return null;
            });
        } finally {
            owner(() -> { item.remove(); return null; });
        }
    }

    @Test
    void fallingBlock() {
        FallingBlock fb = spawn(EntityType.FALLING_BLOCK);
        try {
            owner(() -> {
                fb.setBlockData(Material.GRAVEL.createBlockData());
                assertEquals(Material.GRAVEL, fb.getBlockData().getMaterial());
                assertEquals(Material.GRAVEL, fb.getMaterial());
                assertEquals(Material.GRAVEL, fb.getBlockState().getType());
                assertThrows(IllegalArgumentException.class, () -> fb.setBlockData(null));
                assertTrue(fb.getDropItem());
                fb.setDropItem(false);
                assertFalse(fb.getDropItem());
                assertFalse(fb.getCancelDrop());
                fb.setCancelDrop(true);
                assertTrue(fb.getCancelDrop());
                assertFalse(fb.canHurtEntities());
                fb.setDamagePerBlock(2.0F);
                assertEquals(2.0F, fb.getDamagePerBlock());
                assertTrue(fb.canHurtEntities());   // 0 보다 크면 피해 주기가 켜진다
                fb.setHurtEntities(false);
                fb.setMaxDamage(10);
                assertEquals(10, fb.getMaxDamage());
                assertTrue(fb.canHurtEntities());
                assertThrows(IllegalArgumentException.class, () -> fb.setMaxDamage(-1));
                assertThrows(IllegalArgumentException.class, () -> fb.setDamagePerBlock(-1.0F));
                assertTrue(fb.doesAutoExpire());
                fb.shouldAutoExpire(false);
                assertFalse(fb.doesAutoExpire());
                return null;
            });
        } finally {
            owner(() -> { fb.remove(); return null; });
        }
    }
}
