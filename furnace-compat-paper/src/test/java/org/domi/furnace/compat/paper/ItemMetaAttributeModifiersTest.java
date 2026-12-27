package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.common.collect.LinkedHashMultimap;
import com.google.common.collect.Multimap;
import java.util.List;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.domi.furnace.api.item.ItemTag;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

/** ItemMeta 속성 수정자와 마법 부여 도우미 — Paper 1.20.1 CraftMetaItem 기준. */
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

    static AttributeModifier mod(int id, String name, double amount, EquipmentSlot slot) {
        return new AttributeModifier(new UUID(0, id), name, amount, AttributeModifier.Operation.ADD_NUMBER, slot);
    }

    /** Paper 1.20.1: 숨김 표시는 HideFlags 태그라 숨길 것이 없어도 아이템에 남는다. 빈 속성 목록은 아무 태그도 만들지 않는다. */
    @Test
    void hideFlagsAreATagOfTheirOwn() {
        ItemStack star = new ItemStack(Material.NETHER_STAR);
        star.editMeta(m -> m.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ENCHANTS, org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES));
        assertFalse(star.isSimilar(new ItemStack(Material.NETHER_STAR)));
        assertTrue(star.hasItemFlag(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES));
        assertEquals("{HideFlags:3}", star.asFurnace().tag().toString());

        ItemStack hidden = new ItemStack(Material.NETHER_STAR);
        hidden.editMeta(m -> {
            m.setAttributeModifiers(LinkedHashMultimap.create());
            m.addItemFlags(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES);
        });
        assertTrue(hidden.hasItemFlag(org.bukkit.inventory.ItemFlag.HIDE_ATTRIBUTES));
        assertEquals("{HideFlags:2}", hidden.asFurnace().tag().toString());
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
        AttributeModifier speed = mod(1, "speed", 0.25, EquipmentSlot.HAND);
        AttributeModifier armor = mod(2, "armor", 3, EquipmentSlot.CHEST);
        AttributeModifier luck = mod(3, "luck", 1, null);
        assertTrue(m.addAttributeModifier(Attribute.GENERIC_MOVEMENT_SPEED, speed));
        assertTrue(m.addAttributeModifier(Attribute.GENERIC_ARMOR, armor));
        assertTrue(m.addAttributeModifier(Attribute.GENERIC_LUCK, luck));
        // 같은 UUID 는 속성이 달라도 거절한다
        IllegalArgumentException dup = assertThrows(IllegalArgumentException.class, () -> m.addAttributeModifier(Attribute.GENERIC_ARMOR, speed));
        assertEquals("Cannot register AttributeModifier. Modifier is already applied! " + speed, dup.getMessage());
        assertThrows(NullPointerException.class, () -> m.addAttributeModifier(null, speed));

        assertTrue(m.hasAttributeModifiers());
        assertEquals(3, m.getAttributeModifiers().size());
        assertEquals(List.of(speed), List.copyOf(m.getAttributeModifiers(Attribute.GENERIC_MOVEMENT_SPEED)));
        // 자리를 안 정한 수정자는 모든 자리에서 보인다
        assertEquals(List.of(speed, luck), List.copyOf(m.getAttributeModifiers(EquipmentSlot.HAND).values()));
        assertEquals(List.of(armor, luck), List.copyOf(m.getAttributeModifiers(EquipmentSlot.CHEST).values()));
        assertEquals(List.of(luck), List.copyOf(m.getAttributeModifiers(EquipmentSlot.OFF_HAND).values()));

        s.setItemMeta(m);
        assertEquals(ItemTag.parse("{AttributeModifiers:["
                + "{Amount:0.25d,AttributeName:\"minecraft:generic.movement_speed\",Name:\"speed\",Operation:0,Slot:\"mainhand\",UUID:[I;0,0,0,1]},"
                + "{Amount:3.0d,AttributeName:\"minecraft:generic.armor\",Name:\"armor\",Operation:0,Slot:\"chest\",UUID:[I;0,0,0,2]},"
                + "{Amount:1.0d,AttributeName:\"minecraft:generic.luck\",Name:\"luck\",Operation:0,UUID:[I;0,0,0,3]}]}"), s.asFurnace().tag());

        ItemMeta back = s.getItemMeta();
        assertEquals(m.getAttributeModifiers(), back.getAttributeModifiers());
        assertTrue(back.removeAttributeModifier(EquipmentSlot.FEET));   // 자리를 안 정한 luck 이 지워진다
        assertFalse(back.removeAttributeModifier(Attribute.GENERIC_LUCK));
        assertTrue(back.removeAttributeModifier(Attribute.GENERIC_MOVEMENT_SPEED, mod(1, "other", 9, null)));   // UUID 로 찾는다
        assertTrue(back.removeAttributeModifier(Attribute.GENERIC_ARMOR));
        assertFalse(back.hasAttributeModifiers());
    }

    /** 1.20.1 에서는 빈 목록과 null 이 같다: 태그를 안 적으므로 종류 기본값이 살아 있다. */
    @Test
    void emptyAndNullModifiersLeaveNoTag() {
        ItemStack sword = new ItemStack(Material.DIAMOND_SWORD);
        for (Multimap<Attribute, AttributeModifier> none : java.util.Arrays.<Multimap<Attribute, AttributeModifier>>asList(LinkedHashMultimap.create(), null)) {
            ItemMeta m = sword.getItemMeta();
            m.addAttributeModifier(Attribute.GENERIC_ARMOR, mod(1, "a", 1, null));
            m.setAttributeModifiers(none);
            assertFalse(m.hasAttributeModifiers());
            sword.setItemMeta(m);
            assertEquals(ItemTag.NONE, sword.asFurnace().tag());
            assertEquals(new ItemStack(Material.DIAMOND_SWORD), sword);
        }

        Multimap<Attribute, AttributeModifier> withNulls = LinkedHashMultimap.create();
        withNulls.put(Attribute.GENERIC_LUCK, mod(1, "luck", 1, null));
        withNulls.put(Attribute.GENERIC_ARMOR, null);
        ItemMeta m2 = sword.getItemMeta();
        m2.setAttributeModifiers(withNulls);
        assertEquals(1, m2.getAttributeModifiers().size());
    }

    @Test
    void enchantmentHelpersAndLocalizedName() {
        ItemStack s = new ItemStack(Material.DIAMOND_SWORD);
        ItemMeta m = s.getItemMeta();
        assertFalse(m.hasConflictingEnchant(Enchantment.DAMAGE_ALL));   // 아무것도 없으면 거짓
        m.addEnchant(Enchantment.DAMAGE_ALL, 3, true);
        assertTrue(m.hasConflictingEnchant(Enchantment.DAMAGE_ALL));   // 같은 것도 충돌
        assertTrue(m.hasConflictingEnchant(Enchantment.DAMAGE_UNDEAD));
        assertFalse(m.hasConflictingEnchant(Enchantment.DURABILITY));
        assertTrue(m.removeEnchant(Enchantment.DAMAGE_ALL));
        assertFalse(m.hasEnchants());
        s.setItemMeta(m);
        assertEquals(new ItemStack(Material.DIAMOND_SWORD), s);

        m.setDisplayName("x");
        assertFalse(m.hasLocalizedName());
        m.setLocalizedName("loc");
        assertTrue(m.hasLocalizedName());
        s.setItemMeta(m);
        assertEquals("loc", s.getItemMeta().getLocalizedName());
        assertEquals("x", s.getItemMeta().getDisplayName());
    }
}
