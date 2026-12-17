package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import java.util.function.Supplier;
import org.bukkit.Bukkit;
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

/** 보트·광산 수레 Paper 멤버 읽고 쓰기. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityVehicleMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("VehMem");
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
    void boat() {
        Boat boat = spawn(EntityType.BOAT);
        try {
            owner(() -> {
                assertEquals(Boat.Type.OAK, boat.getBoatType());
                assertEquals(TreeSpecies.GENERIC, boat.getWoodType());
                assertEquals(Material.OAK_BOAT, boat.getBoatMaterial());
                assertEquals(0.4, boat.getMaxSpeed());
                assertEquals(0.2, boat.getOccupiedDeceleration());
                assertEquals(-1.0, boat.getUnoccupiedDeceleration());
                assertFalse(boat.getWorkOnLand());
                assertNotNull(boat.getStatus());

                boat.setBoatType(Boat.Type.BAMBOO);
                assertEquals(Boat.Type.BAMBOO, boat.getBoatType());
                assertEquals(TreeSpecies.GENERIC, boat.getWoodType());
                assertEquals(Material.BAMBOO_RAFT, boat.getBoatMaterial());
                boat.setWoodType(TreeSpecies.REDWOOD);
                assertEquals(Boat.Type.SPRUCE, boat.getBoatType());
                assertEquals(TreeSpecies.REDWOOD, boat.getWoodType());
                assertThrows(IllegalArgumentException.class, () -> boat.setBoatType(null));

                boat.setMaxSpeed(0.8);
                boat.setMaxSpeed(-1);   // 음수는 무시
                assertEquals(0.8, boat.getMaxSpeed());
                boat.setOccupiedDeceleration(0.5);
                boat.setOccupiedDeceleration(-3);
                assertEquals(0.5, boat.getOccupiedDeceleration());
                boat.setUnoccupiedDeceleration(-3);   // 음수도 그대로
                assertEquals(-3.0, boat.getUnoccupiedDeceleration());
                boat.setWorkOnLand(true);
                assertTrue(boat.getWorkOnLand());
                return null;
            });
        } finally {
            owner(() -> { boat.remove(); return null; });
        }
    }

    @Test
    void minecart() {
        Minecart cart = spawn(EntityType.MINECART);
        try {
            owner(() -> {
                assertEquals(Material.MINECART, cart.getMinecartMaterial());
                assertEquals(0.4, cart.getMaxSpeed());
                assertTrue(cart.isSlowWhenEmpty());
                assertEquals(0.5, cart.getDerailedVelocityMod().getX());
                assertEquals(0.95, cart.getFlyingVelocityMod().getY());
                assertEquals(6, cart.getDisplayBlockOffset());
                assertEquals(Material.AIR, cart.getDisplayBlockData().getMaterial());

                cart.setDamage(7.5);
                assertEquals(7.5, cart.getDamage());
                cart.setMaxSpeed(0.6);
                cart.setMaxSpeed(-0.1);
                assertEquals(0.6, cart.getMaxSpeed());
                cart.setSlowWhenEmpty(false);
                assertFalse(cart.isSlowWhenEmpty());
                cart.setDerailedVelocityMod(new Vector(0.1, 0.2, 0.3));
                assertEquals(0.2, cart.getDerailedVelocityMod().getY());
                cart.setFlyingVelocityMod(new Vector(0.7, 0.8, 0.9));
                assertEquals(0.9, cart.getFlyingVelocityMod().getZ());

                cart.setDisplayBlockData(Material.STONE.createBlockData());
                assertEquals(Material.STONE, cart.getDisplayBlockData().getMaterial());
                assertEquals(Material.STONE, cart.getDisplayBlock().getItemType());
                cart.setDisplayBlockOffset(12);
                assertEquals(12, cart.getDisplayBlockOffset());
                cart.setDisplayBlockData(null);
                assertEquals(Material.AIR, cart.getDisplayBlockData().getMaterial());
                return null;
            });
        } finally {
            owner(() -> { cart.remove(); return null; });
        }
        for (var e : new Object[][] {{EntityType.CHEST_MINECART, Material.CHEST_MINECART}, {EntityType.FURNACE_MINECART, Material.FURNACE_MINECART},
                {EntityType.TNT_MINECART, Material.TNT_MINECART}, {EntityType.HOPPER_MINECART, Material.HOPPER_MINECART},
                {EntityType.COMMAND_BLOCK_MINECART, Material.COMMAND_BLOCK_MINECART}, {EntityType.SPAWNER_MINECART, Material.MINECART}}) {
            Minecart m = spawn((EntityType) e[0]);
            try {
                assertEquals(e[1], owner(m::getMinecartMaterial), String.valueOf(e[0]));
            } finally {
                owner(() -> { m.remove(); return null; });
            }
        }
    }
}
