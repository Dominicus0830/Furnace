package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.BlockSupport;
import org.bukkit.block.PistonMoveReaction;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/** BlockData 상태 표 멤버·BlockState 사본·Inventory 반복자·최대 개수. 값은 바닐라 상태 표(1.21.1)에서. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class BukkitBlockDataStateMembersTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void blockDataStateTable() {
        BlockData torch = Bukkit.createBlockData("minecraft:torch");
        assertEquals(14, torch.getLightEmission());
        assertFalse(torch.isOccluding());
        BlockData stone = Bukkit.createBlockData("minecraft:stone");
        assertEquals(0, stone.getLightEmission());
        assertTrue(stone.isOccluding());
        assertTrue(stone.requiresCorrectToolForDrops());
        assertFalse(Bukkit.createBlockData("minecraft:dirt").requiresCorrectToolForDrops());
        assertTrue(Bukkit.createBlockData("minecraft:dirt").isPreferredTool(new ItemStack(Material.STICK)));
        assertTrue(stone.isPreferredTool(new ItemStack(Material.DIAMOND_PICKAXE)));
        assertFalse(stone.isPreferredTool(new ItemStack(Material.STICK)));
        assertEquals(PistonMoveReaction.BLOCK, Bukkit.createBlockData("minecraft:bedrock").getPistonMoveReaction());
        assertTrue(Bukkit.createBlockData("minecraft:grass_block").isRandomlyTicked());
        assertFalse(stone.isRandomlyTicked());
        assertTrue(stone.isFaceSturdy(BlockFace.UP, BlockSupport.FULL));
        assertThrows(IllegalArgumentException.class, () -> stone.isFaceSturdy(BlockFace.NORTH_EAST, BlockSupport.FULL));
        assertNotNull(stone.getSoundGroup());
        assertNotNull(stone.getMapColor());
    }

    @Test
    void blockStateCopyAndLegacyData() {
        BlockState s = Bukkit.createBlockData("minecraft:stone").createBlockState();
        BlockState c = s.copy();
        assertEquals(s, c);
        assertNotSame(s, c);
        c.setType(Material.DIRT);
        assertEquals(Material.STONE, s.getType(), "사본을 고쳐도 원본은 그대로");
        assertEquals(Material.STONE, s.getData().getItemType());
        assertEquals(0, s.getRawData());
        s.setRawData((byte) 1);
        assertEquals("minecraft:granite", s.getBlockData().getAsString(), "옛 값 1 인 돌은 화강암(Paper CraftLegacy 표)");
        assertEquals(Material.RED_WOOL, Bukkit.getUnsafe().fromLegacy(Material.LEGACY_WOOL, (byte) 14).getMaterial());
        assertEquals(Material.RED_WOOL, Bukkit.getUnsafe().fromLegacy(Material.WHITE_WOOL, (byte) 14).getMaterial());
        s.setType(Material.STONE);
        assertThrows(IllegalStateException.class, s::getLightLevel, "놓이지 않은 상태는 블록을 물을 수 없다");
        assertTrue(s.isCollidable());
    }

    @Test
    void shulkerBoxColorAndBrushableItem() {
        var plain = (org.bukkit.block.ShulkerBox) Bukkit.createBlockData("minecraft:shulker_box").createBlockState();
        assertNull(plain.getColor());
        var red = (org.bukkit.block.ShulkerBox) Bukkit.createBlockData("minecraft:red_shulker_box").createBlockState();
        assertEquals(org.bukkit.DyeColor.RED, red.getColor());
        var light = (org.bukkit.block.ShulkerBox) Bukkit.createBlockData("minecraft:light_gray_shulker_box").createBlockState();
        assertEquals(org.bukkit.DyeColor.LIGHT_GRAY, light.getColor());
        var sand = (org.bukkit.block.BrushableBlock) Bukkit.createBlockData("minecraft:suspicious_sand").createBlockState();
        assertEquals(Material.AIR, sand.getItem().getType());
        sand.setItem(new ItemStack(Material.DIAMOND, 2));
        assertEquals(Material.DIAMOND, sand.getItem().getType());
        assertEquals(2, sand.getItem().getAmount());
        sand.setItem(null);
        assertEquals(Material.AIR, sand.getItem().getType());
    }

    @Test
    void inventoryIteratorCloseAndMaxStack() {
        var inv = Bukkit.createInventory(null, InventoryType.HOPPER);
        inv.setItem(3, new ItemStack(Material.DIAMOND));
        var it = inv.iterator(3);
        assertEquals(Material.DIAMOND, it.next().getType());
        assertEquals(5, inv.iterator(-1).nextIndex(), "음수는 size+1 을 더한다(Paper)");
        assertEquals(0, inv.close());
        inv.setMaxStackSize(16);
        assertEquals(16, inv.getMaxStackSize());
    }

    @Test
    void mergeCopyToAndPlacementMaterial() {
        org.bukkit.block.data.BlockData base = Bukkit.createBlockData("minecraft:oak_stairs[facing=north,half=bottom]");
        org.bukkit.block.data.BlockData over = Bukkit.createBlockData("minecraft:oak_stairs[half=top]");
        org.bukkit.block.data.BlockData merged = base.merge(over);
        assertEquals("minecraft:oak_stairs[facing=north,half=top,shape=straight,waterlogged=false]", merged.getAsString());
        assertThrows(IllegalArgumentException.class, () -> base.merge(Material.OAK_STAIRS.createBlockData()));
        assertThrows(IllegalArgumentException.class, () -> base.merge(Bukkit.createBlockData("minecraft:stone")));

        org.bukkit.block.data.BlockData target = Bukkit.createBlockData("minecraft:spruce_stairs[facing=east]");
        base.copyTo(target);
        assertEquals("minecraft:spruce_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]", target.getAsString());

        assertEquals(Material.OAK_STAIRS, base.getPlacementMaterial());
        assertEquals(Material.AIR, Material.WATER.createBlockData().getPlacementMaterial());
        assertEquals(Material.WHEAT_SEEDS, Material.WHEAT.createBlockData().getPlacementMaterial());
    }
}
