// 루트 무명 compound + long_array + end 바이트 시퀀스 검증
package org.domi.furnace.server.net.io.nbt;

import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;

class NbtWriterTest {

    @Test
    void writesRootCompound_withLongArray() {
        ByteBuf buf = Unpooled.buffer();
        NbtWriter w = new NbtWriter(buf);
        w.beginRootCompound();
        w.writeLongArray("MOTION_BLOCKING", new long[]{1L, 2L});
        w.endCompound();

        assertEquals(0x0a, buf.readByte());       // 루트 compound 타입
        // 루트는 이름 없음 → 바로 첫 태그
        assertEquals(0x0c, buf.readByte());       // long_array 타입
        assertEquals(15, buf.readUnsignedShort());// 이름 길이 "MOTION_BLOCKING"=15
        byte[] name = new byte[15];
        buf.readBytes(name);
        assertEquals("MOTION_BLOCKING", new String(name, java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(2, buf.readInt());           // 배열 길이
        assertEquals(1L, buf.readLong());
        assertEquals(2L, buf.readLong());
        assertEquals(0x00, buf.readByte());       // end
        assertFalse(buf.isReadable());
        buf.release();
    }

    /** 클라이언트는 DataInput.readUTF 로 읽는다: 이모지·0 이 든 글(표지판 등)을 보통 UTF-8 로 보내면 끊긴다. */
    @Test
    void stringsAreModifiedUtf8() throws Exception {
        NbtCompound c = new NbtCompound();
        c.putString("이름\uD83D\uDE00", "표지판 \uD83D\uDD25\0 끝");
        c.putString("long", "가".repeat(30000));
        c.putInt("after", 1);
        ByteBuf buf = Unpooled.buffer();
        new NbtWriter(buf).writeCompound(c);
        NbtCompound back = (NbtCompound) org.domi.furnace.server.item.NbtVals.readNetwork(buf);
        assertEquals("표지판 \uD83D\uDD25\0 끝", back.getString("이름\uD83D\uDE00"));
        assertEquals("", back.getString("long"));
        assertEquals(1, back.getInt("after"));
        assertFalse(buf.isReadable());
        buf.release();
    }

    /** 디스크(두 쓰기 길 모두): 65535 바이트를 넘는 글 하나는 빈 글이 되고 나머지는 저장된다. */
    @Test
    void anOverlongStringDoesNotFailTheWholeSave() throws Exception {
        NbtCompound c = new NbtCompound();
        c.putString("long", "가".repeat(30000));
        c.putInt("after", 1);
        java.io.ByteArrayOutputStream stream = new java.io.ByteArrayOutputStream();
        NbtIo.write(new java.io.DataOutputStream(stream), c, "");
        for (byte[] bytes : new byte[][]{stream.toByteArray(), NbtIo.toBytes(c, "")}) {
            NbtCompound back = NbtIo.read(bytes);
            assertEquals("", back.getString("long"));
            assertEquals(1, back.getInt("after"));
        }
    }

    @Test
    void writeCompound_emptyCompound_isTypeThenEnd() {
        ByteBuf buf = Unpooled.buffer();
        new NbtWriter(buf).writeCompound(new NbtCompound());

        assertEquals(0x0a, buf.readByte()); // TAG_COMPOUND
        assertEquals(0x00, buf.readByte()); // TAG_END
        assertFalse(buf.isReadable());
        buf.release();
    }

    @Test
    void writeCompound_scalarAndNestedFields_matchByteLayout() {
        NbtCompound inner = new NbtCompound();
        inner.putString("Name", "hi");

        NbtCompound root = new NbtCompound();
        root.putByte("Slot", (byte) 3);
        root.putInt("Id", 42);
        root.putByteArray("Comp", new byte[]{9, 8});
        root.putCompound("Nested", inner);

        ByteBuf buf = Unpooled.buffer();
        new NbtWriter(buf).writeCompound(root);

        assertEquals(0x0a, buf.readByte());       // 루트 TAG_COMPOUND

        assertEquals(0x01, buf.readByte());       // Slot: TAG_BYTE
        assertEquals(4, buf.readUnsignedShort());
        assertEquals("Slot", readAscii(buf, 4));
        assertEquals(3, buf.readByte());

        assertEquals(0x03, buf.readByte());       // Id: TAG_INT
        assertEquals(2, buf.readUnsignedShort());
        assertEquals("Id", readAscii(buf, 2));
        assertEquals(42, buf.readInt());

        assertEquals(0x07, buf.readByte());       // Comp: TAG_BYTE_ARRAY
        assertEquals(4, buf.readUnsignedShort());
        assertEquals("Comp", readAscii(buf, 4));
        assertEquals(2, buf.readInt());
        assertEquals(9, buf.readByte());
        assertEquals(8, buf.readByte());

        assertEquals(0x0a, buf.readByte());       // Nested: TAG_COMPOUND
        assertEquals(6, buf.readUnsignedShort());
        assertEquals("Nested", readAscii(buf, 6));
        assertEquals(0x08, buf.readByte());       //   Name: TAG_STRING
        assertEquals(4, buf.readUnsignedShort());
        assertEquals("Name", readAscii(buf, 4));
        assertEquals(2, buf.readUnsignedShort());
        assertEquals("hi", readAscii(buf, 2));
        assertEquals(0x00, buf.readByte());       // Nested compound 종료

        assertEquals(0x00, buf.readByte());       // 루트 compound 종료
        assertFalse(buf.isReadable());
        buf.release();
    }

    private static String readAscii(ByteBuf buf, int len) {
        byte[] bytes = new byte[len];
        buf.readBytes(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }
}
