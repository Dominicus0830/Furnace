// 1.21.4(DataVersion 4189)로 저장한 아이템·말 안장이 1.21.8 에서 사라지지 않고 읽히는지.
package org.domi.furnace.server.datafix;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.ItemStackNbt;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class Items1214UpgradeTest {

    private static final int V1_21_4 = 4189;

    @BeforeAll
    static void install() {
        ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static NbtCompound compound(String key, Object value) {
        NbtCompound c = new NbtCompound();
        if (value instanceof NbtCompound v) c.putCompound(key, v);
        else if (value instanceof String s) c.putString(key, s);
        else c.putInt(key, (Integer) value);
        return c;
    }

    private static NbtCompound item(String id, NbtCompound components) {
        NbtCompound it = compound("id", id);
        it.putInt("count", 1);
        if (components != null) it.putCompound("components", components);
        return it;
    }

    private static ItemStack upgradeAndRead(NbtCompound old) {
        return ItemStackNbt.read(DataUpgrade.upgradePiece(DataUpgrade.Piece.ITEM_STACK, old, V1_21_4));
    }

    @Test
    void enchantedItemsSurviveAndHiddenFlagsMoveToTooltipDisplay() {
        NbtCompound enchant = compound("levels", compound("minecraft:sharpness", 3));
        enchant.putByte("show_in_tooltip", (byte) 0);
        NbtCompound components = compound("minecraft:enchantments", enchant);
        NbtCompound unbreakable = new NbtCompound();
        unbreakable.putByte("show_in_tooltip", (byte) 0);
        components.putCompound("minecraft:unbreakable", unbreakable);
        components.putCompound("minecraft:hide_additional_tooltip", new NbtCompound());

        ItemStack read = upgradeAndRead(item("minecraft:diamond_sword", components));

        assertFalse(read.isEmpty(), "아이템이 사라지면 안 된다");
        assertEquals(3, ItemTools.enchantmentLevel(read, "minecraft:sharpness"));
        Map<?, ?> display = (Map<?, ?>) ItemTools.component(read, "minecraft:tooltip_display");
        assertTrue(String.valueOf(display).contains("minecraft:enchantments"), String.valueOf(display));
        assertTrue(String.valueOf(display).contains("minecraft:unbreakable"), String.valueOf(display));
        assertNotNull(ItemTools.component(read, "minecraft:unbreakable"));
    }

    @Test
    void storedEnchantmentsOnBooksSurvive() {
        NbtCompound stored = compound("levels", compound("minecraft:mending", 1));
        ItemStack read = upgradeAndRead(item("minecraft:enchanted_book", compound("minecraft:stored_enchantments", stored)));
        assertFalse(read.isEmpty());
        assertTrue(String.valueOf(ItemTools.component(read, "minecraft:stored_enchantments")).contains("minecraft:mending"));
    }

    @Test
    void saddledHorseKeepsItsSaddleAsEquipment() {
        NbtCompound horse = compound("id", "minecraft:horse");
        horse.putCompound("SaddleItem", item("minecraft:saddle", null));
        NbtCompound out = DataUpgrade.upgradePiece(DataUpgrade.Piece.ENTITY, horse, V1_21_4);
        assertEquals("minecraft:saddle", out.getCompound("equipment").getCompound("saddle").getString("id"), out.toString());
    }
}
