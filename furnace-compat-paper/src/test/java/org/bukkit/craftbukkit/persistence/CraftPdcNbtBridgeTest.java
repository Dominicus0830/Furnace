package org.bukkit.craftbukkit.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataType;
import org.domi.furnace.compat.paper.ItemPdc;
import org.junit.jupiter.api.Test;

/** Paper CraftPersistentDataContainer 의 clear()·toTagCompound(): 항목을 지우고, 항목을 담은 새 NMS compound 를 낸다. */
class CraftPdcNbtBridgeTest {

    static final NamespacedKey A = new NamespacedKey("t", "a");
    static final NamespacedKey B = new NamespacedKey("t", "b");

    @Test
    void toTagCompoundHoldsEveryEntryAsACopy() {
        var c = new CraftPersistentDataContainer(new ItemPdc(null));
        c.set(A, PersistentDataType.STRING, "hello");
        c.set(B, PersistentDataType.INTEGER, 42);
        net.minecraft.nbt.CompoundTag tag = c.toTagCompound();
        assertEquals(2, tag.size());
        assertEquals("t:a", tag.getAllKeys().stream().sorted().findFirst().orElseThrow());
        assertEquals("hello", ((net.minecraft.nbt.StringTag) tag.get("t:a")).getAsString());
        assertEquals(42, ((net.minecraft.nbt.IntTag) tag.get("t:b")).getAsInt());
        tag.putInt("t:b", 7);
        assertEquals(42, c.get(B, PersistentDataType.INTEGER), "복사본을 고쳐도 컨테이너는 그대로");
        assertNotSame(tag, c.toTagCompound());
    }

    @Test
    void clearRemovesEveryEntry() {
        var c = new CraftPersistentDataContainer(new ItemPdc(null));
        c.set(A, PersistentDataType.STRING, "x");
        c.set(B, PersistentDataType.LONG, 1L);
        assertFalse(c.isEmpty());
        c.clear();
        assertTrue(c.isEmpty());
        assertEquals(0, c.toTagCompound().size());
    }
}
