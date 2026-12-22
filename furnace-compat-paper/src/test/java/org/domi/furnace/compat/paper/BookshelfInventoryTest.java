package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.ChiseledBookshelf;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.*;

/** 조각된 책장: 전용 인벤토리 형과 마지막으로 만진 칸. */
class BookshelfInventoryTest {

    @Test
    void typedInventoryAndLastSlot() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            TestPlayer tp = server.join("Shelf");
            server.tick(3);
            var loc = tp.player().location();
            BlockPos at = new BlockPos((int) Math.floor(loc.x()) + 2, -20, (int) Math.floor(loc.z()));
            server.loadChunk(at.chunkX(), at.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(at, () -> {
                var block = world.getBlockAt(at.x(), at.y(), at.z());
                block.setType(Material.CHISELED_BOOKSHELF);
                var shelf = (ChiseledBookshelf) block.getState();
                assertEquals(-1, shelf.getLastInteractedSlot());
                shelf.getSnapshotInventory().setItem(2, new ItemStack(Material.BOOK));
                shelf.setLastInteractedSlot(4);
                shelf.update();
                var placed = (ChiseledBookshelf) block.getState(false);
                assertEquals(Material.BOOK, placed.getInventory().getItem(2).getType());
                assertNotNull(placed.getInventory().getHolder());
                assertEquals(4, ((ChiseledBookshelf) block.getState()).getLastInteractedSlot());
                return null;
            });
        }
    }
}
