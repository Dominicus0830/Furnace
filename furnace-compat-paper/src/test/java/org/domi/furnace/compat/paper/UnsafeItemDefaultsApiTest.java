package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper UnsafeValues#modifyItemStack·getDefaultAttributeModifiers 와 Material·ItemType 의 기본 속성(바닐라 1.21.1 원형·코드 기본값). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnsafeItemDefaultsApiTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        Bukkit.setServer(CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    private static void assertModifier(AttributeModifier m, String key, double amount, EquipmentSlotGroup group) {
        assertEquals(NamespacedKey.fromString(key), m.getKey());
        assertEquals(amount, m.getAmount());
        assertEquals(AttributeModifier.Operation.ADD_NUMBER, m.getOperation());
        assertEquals(group, m.getSlotGroup());
    }

    @Test
    void swordDefaultsComeFromThePrototypeComponent() {
        var m = Bukkit.getUnsafe().getDefaultAttributeModifiers(Material.DIAMOND_SWORD, EquipmentSlot.HAND);
        assertEquals(List.of(Attribute.GENERIC_ATTACK_DAMAGE, Attribute.GENERIC_ATTACK_SPEED), List.copyOf(m.keySet()));
        assertModifier(m.get(Attribute.GENERIC_ATTACK_DAMAGE).iterator().next(), "minecraft:base_attack_damage", 6.0, EquipmentSlotGroup.MAINHAND);
        assertModifier(m.get(Attribute.GENERIC_ATTACK_SPEED).iterator().next(), "minecraft:base_attack_speed", (double) -2.4f, EquipmentSlotGroup.MAINHAND);   // 바닐라 SwordItem 은 float 를 넓힌다
        assertTrue(Material.DIAMOND_SWORD.getDefaultAttributeModifiers(EquipmentSlot.OFF_HAND).isEmpty());
        assertEquals(2, Material.DIAMOND_SWORD.getDefaultAttributeModifiers().size());
    }

    @Test
    void itemTypeStackBlockAndRarity() {
        var stone = Material.STONE.asItemType();
        assertEquals(new ItemStack(Material.STONE, 1), stone.createItemStack());
        assertEquals(5, stone.createItemStack(5).getAmount());
        assertTrue(stone.hasBlockType());
        assertEquals(Material.STONE.asBlockType(), stone.getBlockType());
        var apple = Material.APPLE.asItemType();
        assertTrue(!apple.hasBlockType());
        assertThrows(IllegalStateException.class, apple::getBlockType);
        assertEquals(org.bukkit.inventory.ItemRarity.COMMON, stone.getItemRarity());
        assertEquals(org.bukkit.inventory.ItemRarity.EPIC, Material.DRAGON_EGG.asItemType().getItemRarity());
        assertEquals(org.bukkit.inventory.ItemRarity.RARE, Material.ENCHANTED_GOLDEN_APPLE.asItemType().getItemRarity());
    }

    @Test
    void armorDefaultsComeFromTheItemCode() {
        var m = Material.DIAMOND_CHESTPLATE.getDefaultAttributeModifiers(EquipmentSlot.CHEST);
        assertModifier(m.get(Attribute.GENERIC_ARMOR).iterator().next(), "minecraft:armor.chestplate", 8.0, EquipmentSlotGroup.CHEST);
        assertModifier(m.get(Attribute.GENERIC_ARMOR_TOUGHNESS).iterator().next(), "minecraft:armor.chestplate", 2.0, EquipmentSlotGroup.CHEST);
        assertTrue(Material.DIAMOND_CHESTPLATE.getDefaultAttributeModifiers(EquipmentSlot.HEAD).isEmpty());
        assertTrue(Material.STONE.getDefaultAttributeModifiers().isEmpty());
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> Bukkit.getUnsafe().getDefaultAttributeModifiers(Material.WATER, EquipmentSlot.HAND));
        assertEquals("WATER is not an item and does not have default attributes", e.getMessage());
        assertThrows(IllegalArgumentException.class, () -> Material.WATER.getDefaultAttributeModifiers());
    }

    @Test
    void modifyItemStackAppliesOnlyTheComponents() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        assertSame(sword, Bukkit.getUnsafe().modifyItemStack(sword, "minecraft:diamond_sword[minecraft:damage=7]"));
        assertEquals(7, ((Damageable) sword.getItemMeta()).getDamage());
        // 아이템 이름은 읽기만 하고 종류는 바꾸지 않는다
        Bukkit.getUnsafe().modifyItemStack(sword, "stick[damage=3,unbreakable={}]");
        assertEquals(Material.DIAMOND_SWORD, sword.getType());
        assertEquals(3, ((Damageable) sword.getItemMeta()).getDamage());
        assertTrue(sword.getItemMeta().isUnbreakable());
        // 기본값과 같은 값은 패치에서 빠진다
        Bukkit.getUnsafe().modifyItemStack(sword, "stick[damage=0]");
        assertTrue(!((Damageable) sword.getItemMeta()).hasDamage());
        // 문법 오류는 로그만 남기고 그대로
        Bukkit.getUnsafe().modifyItemStack(sword, "nope[damage=1]");
        assertEquals(Material.DIAMOND_SWORD, sword.getType());
        assertTrue(sword.getItemMeta().isUnbreakable());
    }
}
