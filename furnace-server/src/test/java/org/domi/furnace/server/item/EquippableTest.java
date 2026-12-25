package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.dispenser.DispenseBehaviors;
import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;
import org.junit.jupiter.api.Test;

/** 1.21.3 minecraft:equippable 컴포넌트 읽기와 발사기 기본 동작 고르기. */
class EquippableTest {

    @Test
    void readsVanillaDefaults() {
        Equippable carpet = Equippable.of(B.stack("red_carpet", 1));
        assertEquals(EquipmentSlot.BODY, carpet.slot());
        assertEquals("minecraft:entity.llama.swag", carpet.equipSound());
        assertTrue(carpet.canBeEquippedBy("minecraft:trader_llama"));
        assertFalse(carpet.canBeEquippedBy("minecraft:horse"));

        Equippable horse = Equippable.of(B.stack("iron_horse_armor", 1));
        assertTrue(horse.canBeEquippedBy("minecraft:horse"));
        assertFalse(horse.canBeEquippedBy("minecraft:donkey"));
        assertFalse(horse.damageOnHurt());

        Equippable pumpkin = Equippable.of(B.stack("carved_pumpkin", 1));
        assertEquals(EquipmentSlot.HEAD, pumpkin.slot());
        assertTrue(pumpkin.canBeEquippedBy("minecraft:player"));
        assertTrue(pumpkin.dispensable());
        assertFalse(pumpkin.swappable());
        assertEquals("minecraft:item.armor.equip_generic", pumpkin.equipSound());
        assertNull(Equippable.of(B.stack("stick", 1)));
        assertNull(Equippable.of(ItemStack.EMPTY));
    }

    /** 컴포넌트를 붙이거나 떼면 발사기도 그대로 따른다. */
    @Test
    void componentDecidesDispenserBehavior() {
        ItemStack stick = B.stack("stick", 1);
        assertSame(DispenseBehaviors.DEFAULT, DispenseBehaviors.get(stick));
        ItemStack hat = ItemTools.with(stick, "minecraft:equippable", Map.of("slot", "head", "allowed_entities", "#minecraft:skeletons"));
        assertSame(DispenseBehaviors.get(B.stack("iron_helmet", 1)), DispenseBehaviors.get(hat));
        assertNotSame(DispenseBehaviors.DEFAULT, DispenseBehaviors.get(hat));
        assertTrue(Equippable.of(hat).canBeEquippedBy("minecraft:bogged"));
        assertFalse(Equippable.of(hat).canBeEquippedBy("minecraft:zombie"));
        ItemStack bare = ItemTools.with(B.stack("iron_helmet", 1), "minecraft:equippable", null);
        assertSame(DispenseBehaviors.DEFAULT, DispenseBehaviors.get(bare));
    }
}
