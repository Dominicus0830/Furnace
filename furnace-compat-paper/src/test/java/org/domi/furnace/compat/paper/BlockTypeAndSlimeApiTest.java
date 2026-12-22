package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Material;
import org.bukkit.Registry;
import org.bukkit.Bukkit;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** BlockType 아이템·블록 데이터 멤버와 Material 옛 이름 찾기(Paper CraftBlockType 과 같은 규칙). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BlockTypeAndSlimeApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void blockTypeItemAndData() {
        var stone = Registry.BLOCK.get(Material.STONE.getKey());
        assertTrue(stone.hasItemType());
        assertEquals(Material.STONE, stone.getItemType().asMaterial());
        assertEquals(Material.STONE, stone.createBlockData().getMaterial());
        assertEquals("minecraft:oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]",
                Registry.BLOCK.get(Material.OAK_STAIRS.getKey()).createBlockData("[facing=east]").getAsString());
        var water = Registry.BLOCK.get(Material.WATER.getKey());
        assertFalse(water.hasItemType());
        assertThrows(IllegalArgumentException.class, water::getItemType);
    }

    @Test
    void typedBlockTypes() {
        var stairs = Registry.BLOCK.get(Material.OAK_STAIRS.getKey());
        assertEquals(org.bukkit.block.data.type.Stairs.class, stairs.getBlockDataClass());
        assertEquals(org.bukkit.block.data.BlockData.class, Registry.BLOCK.get(Material.STONE.getKey()).getBlockDataClass());
        var typed = stairs.typed(org.bukkit.block.data.type.Stairs.class);
        assertEquals("minecraft:oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]",
                typed.createBlockData(d -> d.setFacing(org.bukkit.block.BlockFace.WEST)).getAsString());
        assertEquals("Cannot type block type minecraft:oak_stairs to blockdata type Slab",
                assertThrows(IllegalArgumentException.class, () -> stairs.typed(org.bukkit.block.data.type.Slab.class)).getMessage());
        assertEquals(1.5F, Registry.BLOCK.get(Material.STONE.getKey()).getHardness());
        assertEquals("block.minecraft.oak_stairs", stairs.translationKey());
    }

    @Test
    void typedItemTypes() {
        var head = Registry.ITEM.get(Material.PLAYER_HEAD.getKey());
        assertEquals(org.bukkit.inventory.meta.SkullMeta.class, head.getItemMetaClass());
        var stack = head.typed(org.bukkit.inventory.meta.SkullMeta.class).createItemStack(3, m -> m.setNoteBlockSound(org.bukkit.NamespacedKey.minecraft("block.bell.use")));
        assertEquals(3, stack.getAmount());
        assertEquals("minecraft:block.bell.use", ((org.bukkit.inventory.meta.SkullMeta) stack.getItemMeta()).getNoteBlockSound().toString());
        var stone = Registry.ITEM.get(Material.STONE.getKey());
        assertEquals(org.bukkit.inventory.meta.ItemMeta.class, stone.getItemMetaClass());
        assertThrows(IllegalArgumentException.class, () -> stone.typed(org.bukkit.inventory.meta.SkullMeta.class));
        assertThrows(UnsupportedOperationException.class, () -> Registry.ITEM.get(Material.AIR.getKey()).getItemMetaClass());
        assertEquals(Material.BUCKET, Registry.ITEM.get(Material.LAVA_BUCKET.getKey()).getCraftingRemainingItem().asMaterial());
        assertEquals(64, stone.getMaxStackSize());
    }

    @Test
    void materialLegacyNameLookup() {
        assertEquals(Material.STONE, Material.getMaterial("STONE", true));
        assertNull(Material.getMaterial("stone", true));
    }
}
