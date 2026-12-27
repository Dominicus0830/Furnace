package org.domi.furnace.server.item;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;
import org.junit.jupiter.api.Test;

class ItemObfuscationTest {

    private static ItemStack sword() {
        NbtCompound tag = new NbtCompound();
        tag.putInt("Damage", 100);
        NbtCompound display = new NbtCompound();
        display.putString("Name", "{\"text\":\"secret\"}");
        tag.put("display", display);
        NbtCompound e = new NbtCompound();
        e.putString("id", "minecraft:sharpness");
        e.putInt("lvl", 5);
        NbtList list = new NbtList(NbtIo.TAG_COMPOUND);
        list.add(e);
        tag.put("Enchantments", list);
        return new ItemStack(ItemContext.id("minecraft:item", "minecraft:diamond_sword"), 1).withTag(tag);
    }

    @Test
    void hidesDurabilityNameAndEnchantmentKindButKeepsGlint() {
        ItemStack out = ItemObfuscation.strip(sword(), true, true, false);
        NbtCompound tag = out.tag().copy();
        assertEquals(0, tag.getInt("Damage"));
        assertFalse(tag.getCompound("display").contains("Name"));
        NbtList list = tag.getList("Enchantments");
        assertEquals(1, list.size());
        assertFalse(((NbtCompound) list.get(0)).contains("id"));
    }

    @Test
    void durabilityOnlyKeepsTheRest() {
        NbtCompound tag = ItemObfuscation.strip(sword(), true, false, false).tag().copy();
        assertEquals(0, tag.getInt("Damage"));
        assertTrue(tag.getCompound("display").contains("Name"));
    }
}
