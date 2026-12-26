// 스트림 NBT 배열의 적힌 길이가 실제 바이트보다 길 때: 길이만큼 메모리를 먼저 잡지 않고 읽다가 끝난 것으로 거부한다.
package org.domi.furnace.server.net.io.nbt;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import org.junit.jupiter.api.Test;

class NbtIoArrayLengthTest {

    private static DataInputStream array(byte type, int length, byte[] body) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        DataOutputStream o = new DataOutputStream(b);
        o.writeByte(type);
        o.writeInt(length);
        o.write(body);
        return new DataInputStream(new ByteArrayInputStream(b.toByteArray()));
    }

    @Test
    void falseLengthEndsAsEofInsteadOfAllocating() throws IOException {
        for (byte type : new byte[] {NbtIo.TAG_BYTE_ARRAY, NbtIo.TAG_INT_ARRAY, NbtIo.TAG_LONG_ARRAY}) {
            DataInputStream in = array(type, Integer.MAX_VALUE, new byte[24]);
            assertThrows(EOFException.class, () -> NbtIo.readUnnamed(in), "tag " + type);
        }
    }

    @Test
    void longArraysAreReadWhole() throws IOException {
        int n = 200_003;
        byte[] bytes = new byte[n];
        int[] ints = new int[n];
        long[] longs = new long[n];
        ByteArrayOutputStream ib = new ByteArrayOutputStream(), lb = new ByteArrayOutputStream();
        DataOutputStream io = new DataOutputStream(ib), lo = new DataOutputStream(lb);
        for (int i = 0; i < n; i++) {
            bytes[i] = (byte) (i * 31);
            io.writeInt(ints[i] = i * 7);
            lo.writeLong(longs[i] = i * 13L);
        }
        assertArrayEquals(bytes, (byte[]) NbtIo.readUnnamed(array(NbtIo.TAG_BYTE_ARRAY, n, bytes)));
        assertArrayEquals(ints, (int[]) NbtIo.readUnnamed(array(NbtIo.TAG_INT_ARRAY, n, ib.toByteArray())));
        assertArrayEquals(longs, (long[]) NbtIo.readUnnamed(array(NbtIo.TAG_LONG_ARRAY, n, lb.toByteArray())));
    }
}
