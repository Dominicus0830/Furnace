package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.util.Vector;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** knockback·안장 칸·InventoryType#getMenuType·GameMode#isInvulnerable·ChiseledBookshelf#getSlot. */
class BukkitSmallMembersTest {

    @Test
    void membersBehaveLikePaper() throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            TestPlayer tp = server.join("Small");
            server.tick(3);
            var loc = tp.player().location();
            var at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 1, (int) Math.floor(loc.z()) + 3);
            CraftWorld world = (CraftWorld) Compat.player(tp.player()).getWorld();
            server.onRegion(at, () -> {
                Location l = new Location(world, at.x() + 0.5, at.y(), at.z() + 0.5);
                var horse = (org.bukkit.entity.Horse) world.spawnEntity(l, org.bukkit.entity.EntityType.HORSE);
                horse.getInventory().setSaddle(new org.bukkit.inventory.ItemStack(Material.SADDLE));
                assertEquals(Material.SADDLE, horse.getInventory().getSaddle().getType());
                horse.setVelocity(new Vector(0, 0, 0));
                horse.knockback(1.0, 1.0, 0.0);
                assertTrue(horse.getVelocity().getX() < 0, "바닐라는 방향의 반대로 민다");
                assertThrows(IllegalArgumentException.class, () -> horse.knockback(0, 1, 0));
                world.getBlockAt(at.x(), at.y() - 1, at.z()).setType(Material.CHISELED_BOOKSHELF);
                var shelf = (org.bukkit.block.ChiseledBookshelf) world.getBlockAt(at.x(), at.y() - 1, at.z()).getState();   // 기본은 북쪽을 본다
                assertEquals(0, shelf.getSlot(new Vector(0.9, 0.75, 0)));
                assertEquals(5, shelf.getSlot(new Vector(0.1, 0.25, 0)));
                return null;
            });
            assertEquals(org.bukkit.inventory.MenuType.GENERIC_9X3, InventoryType.CHEST.getMenuType());
            assertEquals(org.bukkit.inventory.MenuType.CRAFTER_3X3, InventoryType.CRAFTER.getMenuType());
            assertNull(InventoryType.CREATIVE.getMenuType());
            assertTrue(GameMode.SPECTATOR.isInvulnerable());
        }
    }
}
