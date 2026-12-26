package org.domi.furnace.compat.nms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;

/** 바닐라 FriendlyByteBuf 도우미가 쓴 값을 그대로 읽는다. */
class NmsByteBufStaticsTest {

    @Test
    void positionTimeAndBitSetHelpersRoundTrip() {
        FriendlyByteBuf b = new FriendlyByteBuf(Unpooled.buffer());
        b.writeChunkPos(new net.minecraft.world.level.ChunkPos(-3, 9));
        b.writeSectionPos(net.minecraft.core.SectionPos.of(4, -2, 7));
        b.writeDate(new java.util.Date(123456789L));
        b.writeInstant(java.time.Instant.ofEpochMilli(987654321L));
        java.util.BitSet bits = new java.util.BitSet();
        bits.set(1);
        bits.set(9);
        b.writeBitSet(bits);
        b.writeFixedBitSet(bits, 16);
        assertEquals(new net.minecraft.world.level.ChunkPos(-3, 9), b.readChunkPos());
        assertEquals(net.minecraft.core.SectionPos.of(4, -2, 7), b.readSectionPos());
        assertEquals(new java.util.Date(123456789L), b.readDate());
        assertEquals(java.time.Instant.ofEpochMilli(987654321L), b.readInstant());
        assertEquals(bits, b.readBitSet());
        assertEquals(bits, b.readFixedBitSet(16));
        assertThrows(io.netty.handler.codec.EncoderException.class, () -> b.writeFixedBitSet(bits, 5));
    }
}
