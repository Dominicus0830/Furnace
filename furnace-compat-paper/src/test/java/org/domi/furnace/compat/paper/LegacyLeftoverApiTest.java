package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Dispenser;
import org.bukkit.entity.Arrow;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.tags.ItemTagType;
import org.bukkit.util.Vector;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;
import org.junit.jupiter.api.Test;

/** 발사기를 코드로 쏘기, 청크 로드 단계, 옛 아이템 태그 저장소. */
@SuppressWarnings("deprecation")
class LegacyLeftoverApiTest {

    @Test
    void dispenserLaunchChunkLevelAndOldTags() {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).start()) {
            Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
            TestPlayer tp = server.join("Left");
            server.tick(3);
            var loc = tp.player().location();
            BlockPos at = new BlockPos((int) Math.floor(loc.x()) + 2, -20, (int) Math.floor(loc.z()));
            server.loadChunk(at.chunkX(), at.chunkZ());
            var world = Compat.world(server.overworld());
            server.onRegion(at, () -> {
                var block = world.getBlockAt(at.x(), at.y(), at.z());
                block.setType(Material.DISPENSER);
                var source = ((Dispenser) block.getState()).getBlockProjectileSource();
                boolean[] seen = new boolean[1];
                Arrow arrow = source.launchProjectile(Arrow.class, new Vector(0, 1, 0), a -> seen[0] = true);
                assertTrue(seen[0]);
                assertEquals(source, arrow.getShooter());
                assertEquals(1.0, arrow.getVelocity().getY(), 1e-6);
                assertThrows(IllegalArgumentException.class, () -> source.launchProjectile(org.bukkit.entity.FishHook.class));
                assertNotNull(block.getChunk().getLoadLevel());

                var meta = new ItemStack(Material.STONE).getItemMeta();
                var key = new NamespacedKey("test", "k");
                meta.getCustomTagContainer().setCustomTag(key, ItemTagType.STRING, "v");
                assertEquals("v", meta.getCustomTagContainer().getCustomTag(key, ItemTagType.STRING));
                var inner = meta.getCustomTagContainer().getAdapterContext().newTagContainer();
                inner.setCustomTag(key, ItemTagType.INTEGER, 3);
                meta.getCustomTagContainer().setCustomTag(key, ItemTagType.TAG_CONTAINER, inner);
                assertEquals(3, meta.getCustomTagContainer().getCustomTag(key, ItemTagType.TAG_CONTAINER).getCustomTag(key, ItemTagType.INTEGER));
                return null;
            });
        }
    }
}
