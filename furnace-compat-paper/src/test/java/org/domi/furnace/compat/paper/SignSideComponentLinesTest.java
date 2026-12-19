package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.craftbukkit.block.sign.CraftSignSide;
import org.domi.furnace.api.nbt.NbtCompound;
import org.junit.jupiter.api.Test;

/** SignSide#lines·line(int)·line(int, Component) — 네 줄, null 은 빈 줄, 범위 밖은 IndexOutOfBounds. */
class SignSideComponentLinesTest {

    private static String plain(Component c) { return PlainTextComponentSerializer.plainText().serialize(c); }

    @Test
    void linesRoundTripThroughNbt() {
        NbtCompound owner = new NbtCompound();
        CraftSignSide side = new CraftSignSide(owner, "front_text");
        assertEquals(4, side.lines().size());
        side.line(1, Component.text("안녕"));
        assertEquals("안녕", plain(side.line(1)));
        assertEquals("안녕", plain(side.lines().get(1)));
        assertEquals("안녕", side.getLine(1));
        side.line(1, null);
        assertEquals("", plain(side.line(1)));
        assertThrows(IndexOutOfBoundsException.class, () -> side.line(4));
        side.line(2, Component.text("c"));
        side.applyTo();
        assertEquals("c", plain(new CraftSignSide(owner, "front_text").line(2)));
    }
}
