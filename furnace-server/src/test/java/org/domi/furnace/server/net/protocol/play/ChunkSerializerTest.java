// 청크 직렬화 헤더(좌표) + 섹션/라이트 카운트 스모크 검증
package org.domi.furnace.server.net.protocol.play;

import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChestBlockEntity;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSnapshot;
import org.domi.furnace.server.world.gen.SuperflatWorldSource;
import org.junit.jupiter.api.Test;

class ChunkSerializerTest {

    @Test
    void serialize_writesCoordsAndIsNonEmpty() {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ChunkColumn col = new SuperflatWorldSource(reg, 6).generate(3, -5);
        ByteBuf buf = Unpooled.buffer();
        ChunkSerializer.serialize(buf, ChunkSnapshot.of(3, -5, col), reg.directBits(), 7); // biomeDirectBits=7(128 biome 가정)

        assertEquals(3, buf.readInt());   // chunkX
        assertEquals(-5, buf.readInt());  // chunkZ
        assertEquals(0x0a, buf.readByte());// heightmap NBT 루트 compound
        assertTrue(buf.readableBytes() > 100, "section/light 데이터 있어야");
        buf.release();
    }

    @Test
    void serialize_writesMotionBlockingAndWorldSurfaceHeightmapTags() {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ChunkColumn col = new SuperflatWorldSource(reg, 6).generate(0, 0);
        ByteBuf buf = Unpooled.buffer();
        ChunkSerializer.serialize(buf, ChunkSnapshot.of(0, 0, col), reg.directBits(), 7);

        buf.readInt(); // chunkX
        buf.readInt(); // chunkZ
        buf.readByte(); // TAG_COMPOUND (root)
        buf.readShort(); // 루트 이름(빈 글)

        assertEquals(0x0c, buf.readByte()); // TAG_LONG_ARRAY
        assertEquals("MOTION_BLOCKING", readNbtString(buf));
        long[] motionBlocking = readLongArray(buf);

        assertEquals(0x0c, buf.readByte()); // TAG_LONG_ARRAY
        assertEquals("WORLD_SURFACE", readNbtString(buf));
        long[] worldSurface = readLongArray(buf);

        // SuperflatWorldSource(air 위 없음)에서는 MOTION_BLOCKING(surface[])과 WORLD_SURFACE(surface[])가
        // 같은 소스 배열에서 나오므로 값이 동일해야 한다.
        assertArrayEquals(motionBlocking, worldSurface);

        assertEquals(0x00, buf.readByte()); // TAG_END(root 종료)
        buf.release();
    }

    private static String readNbtString(ByteBuf buf) {
        int len = buf.readShort();
        byte[] bytes = new byte[len];
        buf.readBytes(bytes);
        return new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
    }

    private static long[] readLongArray(ByteBuf buf) {
        int len = buf.readInt();
        long[] out = new long[len];
        for (int i = 0; i < len; i++) out[i] = buf.readLong();
        return out;
    }

    @Test
    void serialize_noBlockEntities_writesZeroCount() {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ChunkColumn col = new SuperflatWorldSource(reg, 6).generate(0, 0);
        ByteBuf buf = Unpooled.buffer();
        ChunkSerializer.serialize(buf, ChunkSnapshot.of(0, 0, col), reg.directBits(), 7);

        skipToBlockEntities(buf);
        assertEquals(0, Types.readVarInt(buf));
        buf.release();
    }

    @Test
    void serialize_blockEntity_writesPackedXZYTypeIdAndEmptyTag() {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ChunkColumn col = new SuperflatWorldSource(reg, 6).generate(0, 0);
        ItemStack[] items = new ItemStack[27];
        java.util.Arrays.fill(items, ItemStack.EMPTY);
        col.putChest(new ChestBlockEntity(5, 10, 9, items)); // localX=5, localZ=9, y=10 (빈 체스트)
        ByteBuf buf = Unpooled.buffer();
        ChunkSerializer.serialize(buf, ChunkSnapshot.of(0, 0, col), reg.directBits(), 7);

        skipToBlockEntities(buf);
        assertEquals(1, Types.readVarInt(buf)); // count
        int packedXZ = buf.readByte() & 0xFF;
        assertEquals((5 << 4) | 9, packedXZ);
        assertEquals(10, buf.readShort());
        assertEquals(ChunkSnapshot.CHEST_TYPE_ID, Types.readVarInt(buf));
        assertEquals(0x00, buf.readByte()); // 빈 체스트 = TAG_END 1바이트
        buf.release();
    }

    /** 바닐라처럼 가장 높은 블록 섹션의 위 섹션까지만 하늘빛을 보낸다(더 위는 클라이언트가 15 로 읽는다). 15 가 아닌 층이 있으면 거기까지 보낸다. */
    @Test
    void serialize_leavesOutFullSkyFarAboveBlocks() {
        BlockRegistry reg = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
        ChunkColumn col = new SuperflatWorldSource(reg, 6).generate(0, 0);
        int top = col.sections().length - 1;
        while (col.sections()[top].packetNonEmptyCount() == 0) top--;
        assertEquals(top + 3, skyMask(ChunkSnapshot.of(0, 0, col), reg).length());

        int n = col.sections().length;
        byte[][] sky = new byte[n + 2][2048], blk = new byte[n + 2][2048];
        for (byte[] a : sky) java.util.Arrays.fill(a, (byte) -1);
        ChunkSnapshot plain = ChunkSnapshot.of(0, 0, col);
        assertEquals(top + 3, skyMask(withLight(plain, sky, blk), reg).cardinality());
        sky[top + 8][5] = 0x7F;   // 이웃 탑이 드리운 그늘
        var mask = skyMask(withLight(plain, sky, blk), reg);
        assertEquals(top + 9, mask.length());
        assertEquals(top + 9, mask.cardinality());
    }

    /** heightmap NBT(MOTION_BLOCKING + WORLD_SURFACE 2개 태그) + 섹션 블롭을 건너뛰어 블록엔티티 배열 시작 위치로 이동. */
    private static void skipToBlockEntities(ByteBuf buf) {
        buf.readInt(); // chunkX
        buf.readInt(); // chunkZ
        buf.readByte(); // TAG_COMPOUND (root)
        buf.readShort(); // 루트 이름(빈 글)
        skipLongArrayTag(buf); // MOTION_BLOCKING
        skipLongArrayTag(buf); // WORLD_SURFACE
        buf.readByte(); // TAG_END(root 종료)
        int sectionDataLen = Types.readVarInt(buf);
        buf.skipBytes(sectionDataLen);
    }

    private static ChunkSnapshot withLight(ChunkSnapshot s, byte[][] sky, byte[][] blk) {
        return new ChunkSnapshot(s.chunkX(), s.chunkZ(), s.heightmap(), s.worldSurfaceHeightmap(), s.sections(), s.blockEntities(), s.save(), new ChunkSnapshot.Light(sky, blk));
    }

    /** 블록 엔티티가 없는 청크를 직렬화해 하늘빛 마스크를 읽는다. 마스크 수와 배열 수가 맞는지도 본다. */
    private static java.util.BitSet skyMask(ChunkSnapshot snap, BlockRegistry reg) {
        ByteBuf buf = Unpooled.buffer();
        ChunkSerializer.serialize(buf, snap, reg.directBits(), 7);
        skipToBlockEntities(buf);
        assertEquals(0, Types.readVarInt(buf));
        java.util.BitSet[] masks = new java.util.BitSet[4];   // 하늘·블록·빈 하늘·빈 블록
        for (int i = 0; i < 4; i++) masks[i] = java.util.BitSet.valueOf(new long[] {Types.readVarInt(buf) == 0 ? 0 : buf.readLong()});
        assertFalse(masks[0].intersects(masks[2]));
        for (int i = 0; i < 2; i++) {
            int n = Types.readVarInt(buf);
            assertEquals(masks[i].cardinality(), n);
            for (int k = 0; k < n; k++) buf.skipBytes(Types.readVarInt(buf));
        }
        assertEquals(0, buf.readableBytes());
        buf.release();
        return masks[0];
    }

    private static void skipLongArrayTag(ByteBuf buf) {
        buf.readByte(); // TAG_LONG_ARRAY
        int nameLen = buf.readShort();
        buf.skipBytes(nameLen);
        int arrLen = buf.readInt();
        buf.skipBytes(arrLen * 8);
    }

    @Test
    void setCenterChunk_writesVarIntCoords() {
        SetCenterChunk p = new SetCenterChunk(3, -5);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_SET_CHUNK_CACHE_CENTER, p.id());
        ByteBuf buf = Unpooled.buffer();
        p.write(buf);
        assertEquals(3, Types.readVarInt(buf));
        assertEquals(-5, Types.readVarInt(buf));
        buf.release();
    }
}
