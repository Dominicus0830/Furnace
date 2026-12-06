package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.*;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.EquipmentSlot;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.*;

/**
 * Paper 1.21.1 Material 의 아이템·블록 조회(getId·isInteractable·isEmpty·isEdible·isFuel·퇴비·제작 뒤 남는 아이템·착용 칸·번역 키·
 * createBlockData(Consumer)). 연료·퇴비는 서버 표를 묻으므로 시험 서버를 띄운다.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class MaterialItemPropertiesTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    @Test
    void modernMaterialHasNoId() {
        var e = assertThrows(IllegalArgumentException.class, Material.STONE::getId);
        assertEquals("Cannot get ID of Modern Material", e.getMessage());
    }

    @Test
    void interactableFollowsBlockUseMethods() {
        assertTrue(Material.CHEST.isInteractable());
        assertTrue(Material.LEVER.isInteractable());
        assertTrue(Material.OAK_FENCE.isInteractable(), "울타리는 끈 묶기로 useItemOn 을 가진다");
        assertTrue(Material.CAKE.isInteractable());
        assertFalse(Material.STONE.isInteractable());
        assertFalse(Material.AIR.isInteractable());
        assertFalse(Material.BREAD.isInteractable(), "블록이 아니면 거짓");
    }

    @Test
    void emptyAndEdible() {
        assertTrue(Material.AIR.isEmpty());
        assertTrue(Material.CAVE_AIR.isEmpty());
        assertFalse(Material.STONE.isEmpty());
        assertTrue(Material.BREAD.isEdible());
        assertTrue(Material.GOLDEN_APPLE.isEdible());
        assertFalse(Material.STONE.isEdible());
        assertFalse(Material.WATER.isEdible(), "아이템이 아니면 거짓");
    }

    @Test
    void fuelAndCompost() {
        assertTrue(Material.COAL.isFuel());
        assertTrue(Material.BLAZE_ROD.isFuel());
        assertFalse(Material.STONE.isFuel());
        assertFalse(Material.WATER.isFuel());
        assertTrue(Material.WHEAT_SEEDS.isCompostable());
        assertEquals(0.3F, Material.WHEAT_SEEDS.getCompostChance());
        assertEquals(1.0F, Material.CAKE.getCompostChance());
        assertFalse(Material.STONE.isCompostable());
        var e = assertThrows(IllegalArgumentException.class, Material.STONE::getCompostChance);
        assertEquals("The item type minecraft:stone is not compostable", e.getMessage());
        assertThrows(IllegalArgumentException.class, Material.WATER::getCompostChance, "아이템이 아니면");
    }

    @Test
    void remainderAndEquipmentSlot() {
        assertEquals(Material.BUCKET, Material.WATER_BUCKET.getCraftingRemainingItem());
        assertEquals(Material.GLASS_BOTTLE, Material.HONEY_BOTTLE.getCraftingRemainingItem());
        assertNull(Material.STONE.getCraftingRemainingItem());
        var e = assertThrows(IllegalArgumentException.class, Material.WALL_TORCH::getCraftingRemainingItem);
        assertEquals("The Material is not an item!", e.getMessage());

        assertEquals(EquipmentSlot.HEAD, Material.DIAMOND_HELMET.getEquipmentSlot());
        assertEquals(EquipmentSlot.HEAD, Material.CARVED_PUMPKIN.getEquipmentSlot());
        assertEquals(EquipmentSlot.CHEST, Material.ELYTRA.getEquipmentSlot());
        assertEquals(EquipmentSlot.OFF_HAND, Material.SHIELD.getEquipmentSlot());
        assertEquals(EquipmentSlot.BODY, Material.WOLF_ARMOR.getEquipmentSlot());
        assertEquals(EquipmentSlot.BODY, Material.RED_CARPET.getEquipmentSlot(), "Paper 손 표: 라마 양탄자");
        assertEquals(EquipmentSlot.HAND, Material.STONE.getEquipmentSlot());
        assertThrows(IllegalArgumentException.class, Material.WATER::getEquipmentSlot);
    }

    @Test
    void translationKeysFollowVanillaDescriptionIds() {
        assertEquals("block.minecraft.stone", Material.STONE.getTranslationKey());
        assertEquals("block.minecraft.stone", Material.STONE.getItemTranslationKey(), "블록 아이템은 블록 키");
        assertEquals("item.minecraft.bread", Material.BREAD.translationKey());
        assertNull(Material.BREAD.getBlockTranslationKey());
        assertEquals("block.minecraft.torch", Material.WALL_TORCH.getTranslationKey(), "벽 횃불은 asItem(횃불) 키");
        assertNull(Material.WALL_TORCH.getItemTranslationKey());
        assertEquals("block.minecraft.oak_sign", Material.OAK_WALL_SIGN.getBlockTranslationKey());
        assertEquals("item.minecraft.redstone", Material.REDSTONE.getTranslationKey(), "이름 붙은 블록 아이템은 아이템 키");
        assertEquals("block.minecraft.redstone_wire", Material.REDSTONE_WIRE.getTranslationKey());
        assertEquals("item.minecraft.powder_snow_bucket", Material.POWDER_SNOW_BUCKET.getTranslationKey());
        assertEquals("block.minecraft.air", Material.AIR.getItemTranslationKey(), "공기 아이템은 블록 키");
        assertEquals("block.minecraft.water", Material.WATER.getTranslationKey());
    }

    @Test
    void createBlockDataWithConsumer() {
        var seen = new java.util.ArrayList<org.bukkit.block.data.BlockData>();
        var data = Material.OAK_LOG.createBlockData(seen::add);
        assertEquals(java.util.List.of(data), seen);
        assertEquals(Material.OAK_LOG, data.getMaterial());
        assertNotNull(Material.STONE.createBlockData((java.util.function.Consumer<org.bukkit.block.data.BlockData>) null));
    }
}
