package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import org.domi.furnace.server.entity.Consuming;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

/** 1.21.4: 관리자 전용 아이템 NBT 경고와 물약 색. */
class OpItemDataTest {

    private static ItemStack stack(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1, ComponentPatch.EMPTY); }

    private static NbtCompound id(String id) {
        NbtCompound c = new NbtCompound();
        c.tags().put("id", id);
        return c;
    }

    @Test
    void warningOnlyForOperatorsAndOperatorOnlyTypes() {
        ItemStack sign = ItemTools.with(stack("minecraft:oak_sign"), "minecraft:block_entity_data", id("sign"));
        assertTrue(OpItemData.shouldPrintWarning(sign, 2));
        assertFalse(OpItemData.shouldPrintWarning(sign, 1));
        ItemStack chest = ItemTools.with(stack("minecraft:chest"), "minecraft:block_entity_data", id("chest"));
        assertFalse(OpItemData.shouldPrintWarning(chest, 4));
        ItemStack egg = ItemTools.with(stack("minecraft:pig_spawn_egg"), "minecraft:entity_data", id("spawner_minecart"));
        assertTrue(OpItemData.shouldPrintWarning(egg, 2));
        assertNull(OpItemData.blockEntityType(id("minecraft:not_a_block_entity")));
    }

    @Test
    void potionColorIsOpaqueAndCustomColorWins() {
        ItemStack mixed = ItemTools.with(stack("minecraft:potion"), "minecraft:potion_contents", Map.of("potion", "minecraft:swiftness"));
        assertEquals(0xFF, Consuming.potionColor(mixed) >>> 24);
        ItemStack custom = ItemTools.with(stack("minecraft:potion"), "minecraft:potion_contents", Map.of("custom_color", 0x123456, "custom_effects", List.of()));
        assertEquals(0x123456, Consuming.potionColor(custom));
    }
}
