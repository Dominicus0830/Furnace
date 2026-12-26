package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** Paper UnsafeValues#modifyItemStack·getDefaultAttributeModifiers 와 Material 의 기본 속성(바닐라 1.20.1 아이템 코드의 값)·희귀도. */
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

    private static void assertModifier(AttributeModifier m, String name, double amount, EquipmentSlot slot) {
        assertEquals(name, m.getName());
        assertEquals(amount, m.getAmount());
        assertEquals(AttributeModifier.Operation.ADD_NUMBER, m.getOperation());
        assertEquals(slot, m.getSlot());
    }

    @Test
    void swordDefaultsComeFromTheItemCode() {
        var m = Bukkit.getUnsafe().getDefaultAttributeModifiers(Material.DIAMOND_SWORD, EquipmentSlot.HAND);
        assertEquals(List.of(Attribute.GENERIC_ATTACK_DAMAGE, Attribute.GENERIC_ATTACK_SPEED), List.copyOf(m.keySet()));
        assertModifier(m.get(Attribute.GENERIC_ATTACK_DAMAGE).iterator().next(), "Weapon modifier", 6.0, EquipmentSlot.HAND);
        assertModifier(m.get(Attribute.GENERIC_ATTACK_SPEED).iterator().next(), "Weapon modifier", (double) -2.4f, EquipmentSlot.HAND);   // 바닐라 SwordItem 은 float 를 넓힌다
        assertTrue(Material.DIAMOND_SWORD.getDefaultAttributeModifiers(EquipmentSlot.OFF_HAND).isEmpty());
        assertEquals(m, Material.DIAMOND_SWORD.getItemAttributes(EquipmentSlot.HAND));
    }

    @Test
    void rarity() {
        assertEquals(io.papermc.paper.inventory.ItemRarity.COMMON, Material.STONE.getItemRarity());
        assertEquals(io.papermc.paper.inventory.ItemRarity.EPIC, Material.DRAGON_EGG.getItemRarity());
        assertEquals(io.papermc.paper.inventory.ItemRarity.RARE, Material.GOLDEN_APPLE.getItemRarity());
        ItemStack apple = new ItemStack(Material.APPLE);
        apple.addUnsafeEnchantment(org.bukkit.enchantments.Enchantment.DURABILITY, 1);
        assertEquals(io.papermc.paper.inventory.ItemRarity.RARE, apple.getRarity(), "마법이 걸리면 한 단계(흔함·안 흔함은 희귀)로 오른다");
    }

    @Test
    void armorDefaultsComeFromTheItemCode() {
        var m = Material.DIAMOND_CHESTPLATE.getDefaultAttributeModifiers(EquipmentSlot.CHEST);
        assertModifier(m.get(Attribute.GENERIC_ARMOR).iterator().next(), "Armor modifier", 8.0, EquipmentSlot.CHEST);
        assertModifier(m.get(Attribute.GENERIC_ARMOR_TOUGHNESS).iterator().next(), "Armor toughness", 2.0, EquipmentSlot.CHEST);
        assertTrue(Material.DIAMOND_CHESTPLATE.getDefaultAttributeModifiers(EquipmentSlot.HEAD).isEmpty());
        assertTrue(Material.STONE.getDefaultAttributeModifiers(EquipmentSlot.HAND).isEmpty());
        // Paper: Unsafe 를 바로 부르면 아이템을 못 찾아 NPE, Material 로 부르면 먼저 살핀다
        assertThrows(NullPointerException.class, () -> Bukkit.getUnsafe().getDefaultAttributeModifiers(Material.WATER, EquipmentSlot.HAND));
        assertEquals("WATER is not an item and therefore does not have attributes", assertThrows(IllegalArgumentException.class,
                () -> Material.WATER.getItemAttributes(EquipmentSlot.HAND)).getMessage());
        assertEquals("The Material is not an item!", assertThrows(IllegalArgumentException.class,
                () -> Material.WATER.getDefaultAttributeModifiers(EquipmentSlot.HAND)).getMessage());
    }

    @Test
    void modifyItemStackReplacesTheTag() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        assertSame(sword, Bukkit.getUnsafe().modifyItemStack(sword, "{Damage:7,foo:1b}"));
        assertEquals(7, ((Damageable) sword.getItemMeta()).getDamage());
        assertEquals(ItemTag.parse("{Damage:7,foo:1b}"), sword.asFurnace().tag());
        // 태그 전체를 갈아 끼운다
        Bukkit.getUnsafe().modifyItemStack(sword, "{Unbreakable:1b}");
        assertTrue(sword.getItemMeta().isUnbreakable());
        assertTrue(!((Damageable) sword.getItemMeta()).hasDamage());
        // 문법 오류는 로그만 남기고 그대로
        Bukkit.getUnsafe().modifyItemStack(sword, "{Damage");
        assertEquals(ItemTag.parse("{Unbreakable:1b}"), sword.asFurnace().tag());
    }
}
