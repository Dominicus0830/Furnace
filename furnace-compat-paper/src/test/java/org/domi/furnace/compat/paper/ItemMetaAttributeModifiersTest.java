package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemRarity;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.api.item.AttributeModifiers;
import org.domi.furnace.api.item.ItemComponents;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** ItemMeta 속성 수정자·희귀도·최대 묶음 수 등 Paper 1.21.1 CraftMetaItem 멤버(패치 칸만 보는 규칙). */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ItemMetaAttributeModifiersTest {

    FurnaceTestServer server;

    @BeforeAll
    void start() {
        server = FurnaceTestServer.builder().failFast(false).start();
        Bukkit.setServer(org.bukkit.craftbukkit.CraftServer.INSTANCE);
    }

    @AfterAll
    void stop() { server.close(); }

    static AttributeModifier mod(String key, double amount, EquipmentSlotGroup slot) {
        return new AttributeModifier(NamespacedKey.fromString(key), amount, AttributeModifier.Operation.ADD_NUMBER, slot);
    }

    /** Paper: 마법 부여·속성 칸이 없으면 숨김 표시만으로 컴포넌트가 생기지 않는다. 빈 속성 목록을 넣었으면 숨긴 빈 속성이 붙는다. */
    @Test
    void hideFlagsAloneAddNoComponents() {
        ItemStack star = new ItemStack(Material.NETHER_STAR);
        star.editMeta(m -> m.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS, org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES));
        assertTrue(star.isSimilar(new ItemStack(Material.NETHER_STAR)), "안 건드린 아이템과 겹쳐야 한다");
        assertFalse(star.hasItemFlag(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES));

        ItemStack hidden = new ItemStack(Material.NETHER_STAR);
        hidden.editMeta(m -> {
            m.setAttributeModifiers(LinkedHashMultimap.create());
            m.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        });
        assertTrue(hidden.hasItemFlag(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES));
        assertFalse(hidden.isSimilar(star));
    }

    /** 종류 기본값(검의 공격력)은 메타 칸이 아니다: Paper 처럼 없음. */
    @Test
    void prototypeModifiersAreNotMetaModifiers() {
        ItemMeta m = new ItemStack(Material.DIAMOND_SWORD).getItemMeta();
        assertFalse(m.hasAttributeModifiers());
        assertNull(m.getAttributeModifiers());
        assertNull(m.getAttributeModifiers(Attribute.GENERIC_ATTACK_DAMAGE));
        assertTrue(m.getAttributeModifiers(EquipmentSlot.HAND).isEmpty());
        assertFalse(m.removeAttributeModifier(Attribute.GENERIC_ATTACK_DAMAGE));
    }

    @Test
    void addReadRemoveRoundTripsThroughTheStack() {
        ItemStack s = new ItemStack(Material.STICK);
        ItemMeta m = s.getItemMeta();
        AttributeModifier speed = mod("test:speed", 0.25, EquipmentSlotGroup.MAINHAND);
        AttributeModifier armor = mod("test:armor", 3, EquipmentSlotGroup.ARMOR);
        assertTrue(m.addAttributeModifier(Attribute.GENERIC_MOVEMENT_SPEED, speed));
        assertTrue(m.addAttributeModifier(Attribute.GENERIC_ARMOR, armor));
        // 같은 속성에 같은 키는 거절, 다른 속성이면 괜찮다
        IllegalArgumentException dup = assertThrows(IllegalArgumentException.class, () -> m.addAttributeModifier(Attribute.GENERIC_MOVEMENT_SPEED, speed));
        assertEquals("Cannot register AttributeModifier. Modifier is already applied! " + speed, dup.getMessage());
        assertThrows(NullPointerException.class, () -> m.addAttributeModifier(null, speed));

        assertTrue(m.hasAttributeModifiers());
        assertEquals(2, m.getAttributeModifiers().size());
        assertEquals(List.of(speed), List.copyOf(m.getAttributeModifiers(Attribute.GENERIC_MOVEMENT_SPEED)));
        assertEquals(1, m.getAttributeModifiers(EquipmentSlot.HAND).size());
        assertEquals(1, m.getAttributeModifiers(EquipmentSlot.CHEST).size());
        assertTrue(m.getAttributeModifiers(EquipmentSlot.OFF_HAND).isEmpty());

        s.setItemMeta(m);
        AttributeModifiers c = CompatItems.toFurnace(s).get(ItemComponents.ATTRIBUTE_MODIFIERS);
        assertEquals(2, c.modifiers().size());
        assertEquals(new AttributeModifiers.Entry("minecraft:generic.movement_speed", "test:speed", 0.25, AttributeModifiers.Operation.ADD_VALUE, "mainhand"),
                c.modifiers().get(0));

        ItemMeta back = s.getItemMeta();
        assertEquals(m.getAttributeModifiers(), back.getAttributeModifiers());
        assertTrue(back.removeAttributeModifier(EquipmentSlot.FEET));   // armor 묶음은 발에도 걸린다
        assertFalse(back.removeAttributeModifier(Attribute.GENERIC_ARMOR));
        assertTrue(back.removeAttributeModifier(Attribute.GENERIC_MOVEMENT_SPEED, mod("test:speed", 9, EquipmentSlotGroup.ANY)));   // 키로 찾는다
        assertFalse(back.hasAttributeModifiers());
    }

    @Test
    void setAttributeModifiersEmptyClearsDefaultsAndNullRestoresThem() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta m = sword.getItemMeta();
        m.setAttributeModifiers(LinkedHashMultimap.create());
        sword.setItemMeta(m);
        assertTrue(CompatItems.toFurnace(sword).get(ItemComponents.ATTRIBUTE_MODIFIERS).modifiers().isEmpty());

        ItemMeta m2 = sword.getItemMeta();
        m2.setAttributeModifiers(null);
        sword.setItemMeta(m2);
        assertEquals(new ItemStack(Material.DIAMOND_SWORD), sword);

        Multimap<Attribute, AttributeModifier> withNulls = LinkedHashMultimap.create();
        withNulls.put(Attribute.GENERIC_LUCK, mod("test:luck", 1, EquipmentSlotGroup.ANY));
        m2.setAttributeModifiers(withNulls);
        assertEquals(1, m2.getAttributeModifiers().size());
    }

    @Test
    void rarityStackSizeGlintAndFireResistantReadOnlyThePatch() {
        ItemMeta netherite = new ItemStack(Material.NETHERITE_SWORD).getItemMeta();
        assertFalse(netherite.isFireResistant());   // 종류 기본값은 메타 칸이 아니다(Paper)
        ItemMeta apple = new ItemStack(Material.ENCHANTED_GOLDEN_APPLE).getItemMeta();
        assertFalse(apple.hasEnchantmentGlintOverride());
        assertFalse(apple.hasRarity());
        assertThrows(IllegalStateException.class, apple::getRarity);
        assertFalse(apple.hasMaxStackSize());
        assertThrows(IllegalStateException.class, apple::getMaxStackSize);

        ItemStack s = new ItemStack(Material.STICK);
        ItemMeta m = s.getItemMeta();
        assertThrows(IllegalArgumentException.class, () -> m.setMaxStackSize(0));
        assertThrows(IllegalArgumentException.class, () -> m.setMaxStackSize(100));
        m.setMaxStackSize(16);
        m.setRarity(ItemRarity.EPIC);
        s.setItemMeta(m);
        ItemMeta back = s.getItemMeta();
        assertEquals(16, back.getMaxStackSize());
        assertEquals(ItemRarity.EPIC, back.getRarity());
        assertEquals(16, s.getMaxStackSize());
        back.setMaxStackSize(null);
        back.setRarity(null);
        s.setItemMeta(back);
        assertEquals(new ItemStack(Material.STICK), s);
        assertEquals(net.kyori.adventure.text.format.NamedTextColor.LIGHT_PURPLE, ItemRarity.EPIC.color());
    }

    @Test
    void enchantmentHelpersAndLocalizedName() {
        ItemStack s = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta m = s.getItemMeta();
        assertFalse(m.hasConflictingEnchant(Enchantment.DAMAGE_ALL));   // 아무것도 없으면 거짓
        m.addEnchant(Enchantment.DAMAGE_ALL, 3, true);
        assertTrue(m.hasConflictingEnchant(Enchantment.DAMAGE_ALL));   // 같은 것도 충돌(시험 서버엔 마법 부여 정의가 없어 다른 짝은 정답기 몫)
        m.removeEnchantments();
        assertFalse(m.hasEnchants());
        s.setItemMeta(m);
        assertEquals(new ItemStack(Material.DIAMOND_SWORD), s);   // 지움 표시 없이 패치에서 빠진다

        m.setDisplayName("x");
        assertFalse(m.hasLocalizedName());
        assertEquals("x", m.getLocalizedName());
    }
}
