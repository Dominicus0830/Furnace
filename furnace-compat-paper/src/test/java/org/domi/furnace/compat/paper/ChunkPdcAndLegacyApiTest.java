package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.bukkit.Chunk;
import org.bukkit.Material;
import org.bukkit.persistence.PersistentDataHolder;
import org.junit.jupiter.api.Test;

/** 청크 PDC·Block#getData·Material 옛 API 모양(Paper 와 같은 시그니처·모던 Material 의 옛 값). */
class ChunkPdcAndLegacyApiTest {

    @Test
    void chunkIsPersistentDataHolder() throws Exception {
        assertEquals(true, PersistentDataHolder.class.isAssignableFrom(Chunk.class));
        assertNotNull(Chunk.class.getMethod("getPersistentDataContainer"));
        assertNotNull(Chunk.class.getMethod("isGenerated"));
        assertEquals(org.bukkit.block.BlockState[].class, Chunk.class.getMethod("getTileEntities").getReturnType());
        assertNotNull(Chunk.class.getMethod("getTileEntities", java.util.function.Predicate.class, boolean.class));
        assertNotNull(org.bukkit.inventory.ItemStack.class.getMethod("serializeAsBytes"));
        assertNotNull(org.bukkit.inventory.ItemStack.class.getMethod("deserializeBytes", byte[].class));
    }

    @Test
    void materialLegacyMembers() {
        assertEquals(Material.STONE, Material.matchMaterial("stone", true));
        assertThrows(IllegalArgumentException.class, () -> Material.STONE.getNewData((byte) 0));
        assertEquals("minecraft:stone", Material.STONE.key().asString());
        assertNotNull(Material.STONE.asBlockType());
    }

    @Test
    void worldIsPersistentDataHolder() throws Exception {
        assertEquals(true, PersistentDataHolder.class.isAssignableFrom(org.bukkit.World.class));
        assertEquals(org.bukkit.persistence.PersistentDataContainer.class, org.bukkit.World.class.getMethod("getPersistentDataContainer").getReturnType());
    }
}
