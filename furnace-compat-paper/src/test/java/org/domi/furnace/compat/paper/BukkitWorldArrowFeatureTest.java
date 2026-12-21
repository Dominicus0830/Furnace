package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.FeatureFlag;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.util.Vector;
import org.domi.furnace.compat.nms.NmsOwner;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** World#getFeatureFlags·isEnabledByFeature·findLightningRod/Target·spawnArrow·spawn(…SpawnReason,boolean,Consumer). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitWorldArrowFeatureTest {

    FurnaceTestServer server;
    World world;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        server.join("Rhea");
        server.tick(3);
        world = Compat.world(server.overworld());
    }

    @AfterAll
    void stop() { server.close(); }

    private <T> T owned(int x, int z, java.util.function.Supplier<T> task) {
        return NmsOwner.call(server.overworld(), x, 64, z, "test", task);
    }

    @Test
    void featureFlagsContainVanilla() {
        assertTrue(world.getFeatureFlags().contains(FeatureFlag.VANILLA));
        assertTrue(Material.STONE.isEnabledByFeature(world));
        assertTrue(Material.STONE.asBlockType().isEnabledByFeature(world));
        assertTrue(Material.STONE.asItemType().isEnabledByFeature(world));
    }

    @Test
    void spawnArrowShootsAndAdds() {
        var arrow = owned(0, 0, () -> world.spawnArrow(new Location(world, 0.5, 100, 0.5, 90f, 0f), new Vector(1, 0, 0), 1.0f, 0f));
        assertNotNull(arrow);
        assertTrue(arrow.getVelocity().getX() > 0.9);
        var spectral = owned(0, 0, () -> world.spawnArrow(new Location(world, 0.5, 100, 0.5), new Vector(0, 1, 0), 2f, 0f, org.bukkit.entity.SpectralArrow.class));
        assertEquals(org.bukkit.entity.EntityType.SPECTRAL_ARROW, spectral.getType());
    }

    @Test
    void spawnWithReasonAndRandomize() {
        var pig = owned(0, 0, () -> world.spawn(new Location(world, 2.5, 100, 2.5), org.bukkit.entity.Pig.class, SpawnReason.SPAWNER_EGG, false, p -> {}));
        assertNotNull(pig);
        var pig2 = owned(0, 0, () -> world.spawn(new Location(world, 4.5, 100, 4.5), org.bukkit.entity.Pig.class, p -> {}, SpawnReason.CUSTOM));
        assertNotNull(pig2);
    }

    @Test
    void findLightningWithoutRodIsNullForRodAndTarget() {
        assertNull(owned(0, 0, () -> world.findLightningRod(new Location(world, 8, 100, 8))));
        // 피뢰침도 하늘이 보이는 생물도 없는 칸 → null (플레이어가 멀리 있다)
        assertNull(owned(0, 0, () -> world.findLightningTarget(new Location(world, 14, 100, 14))));
    }

    @Test
    void destroySpeedFollowsToolRulesAndEfficiency() {
        var stone = Material.STONE.createBlockData();
        var diamond = new org.bukkit.inventory.ItemStack(Material.DIAMOND_PICKAXE);
        assertEquals(1.0f, stone.getDestroySpeed(new org.bukkit.inventory.ItemStack(Material.AIR)));
        assertEquals(8.0f, stone.getDestroySpeed(diamond));
        diamond.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.EFFICIENCY, 5);
        assertEquals(8.0f, stone.getDestroySpeed(diamond, false));
        assertEquals(34.0f, stone.getDestroySpeed(diamond, true));   // 8 + (5*5+1)
        assertEquals(1.0f, Material.DIRT.createBlockData().getDestroySpeed(new org.bukkit.inventory.ItemStack(Material.WOODEN_PICKAXE), true));
    }
}
