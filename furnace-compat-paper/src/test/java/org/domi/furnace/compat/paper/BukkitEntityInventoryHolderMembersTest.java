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

/** 양동이(InvHoldable) Paper 멤버. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitEntityInventoryHolderMembersTest {

    FurnaceTestServer server;
    TestPlayer tp;
    World world;
    BlockPos origin;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
        tp = server.join("InvHold");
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

    <E extends Entity & org.bukkit.inventory.InventoryHolder> void check(EntityType type, int size, org.bukkit.event.inventory.InventoryType invType) {
        with(type, (E e) -> {
            var inv = e.getInventory();
            assertEquals(size, inv.getSize());
            assertEquals(invType, inv.getType());
            assertSame(e, inv.getHolder());
            inv.setItem(0, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3));
            assertEquals(Material.DIAMOND, e.getInventory().getItem(0).getType());
            assertEquals(3, e.getInventory().getItem(0).getAmount());
        });
    }

    @Test
    void holders() {
        check(EntityType.CHEST_MINECART, 27, org.bukkit.event.inventory.InventoryType.CHEST);
        check(EntityType.HOPPER_MINECART, 5, org.bukkit.event.inventory.InventoryType.HOPPER);
        check(EntityType.OAK_CHEST_BOAT, 27, org.bukkit.event.inventory.InventoryType.CHEST);
        check(EntityType.PILLAGER, 5, org.bukkit.event.inventory.InventoryType.CHEST);
    }
}
