// ChunkColumn을 level_chunk_with_light body로 직렬화(섹션 팰릿 + 높이맵 셋 + 빛)
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.BitSet;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtWriter;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSnapshot;
import org.domi.furnace.server.world.FirstSeenIndex;
import org.domi.furnace.server.world.Palette;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundLevelChunkPacketData")
public final class ChunkSerializer {

    private static final byte[] FULL_SKYLIGHT = new byte[2048];
    static {
        java.util.Arrays.fill(FULL_SKYLIGHT, (byte) 0xFF);
    }

    private ChunkSerializer() {}

    /** Heightmap.Types 번호. */
    private static final int WORLD_SURFACE = 1, MOTION_BLOCKING = 4, MOTION_BLOCKING_NO_LEAVES = 5;

    private static void writeHeightmap(ByteBuf buf, int type, long[] data) {
        Types.writeVarInt(buf, type);
        Types.writeVarInt(buf, data.length);
        for (long l : data) buf.writeLong(l);
    }

    public static void serialize(ByteBuf buf, ChunkSnapshot snap,
                                 int blockDirectBits, int biomeDirectBits) {
        serialize(buf, snap, blockDirectBits, biomeDirectBits, ChunkColumn.MIN_Y, true);
    }

    /**
     * 차원별: 빛 섹션은 (minY>>4)-1 부터 섹션 수 + 2 개. 하늘빛이 없는 차원(네더·엔드)은 바닐라처럼 하늘빛 마스크를 모두 비운다
     * (하늘빛 층 리스너가 없어 채움·빈 표시 둘 다 없다).
     */
    public static void serialize(ByteBuf buf, ChunkSnapshot snap, int blockDirectBits, int biomeDirectBits,
                                 int minY, boolean hasSkyLight) {
        final int LIGHT_SECTIONS = snap.sections().length + 2;
        final int lightBase = org.domi.furnace.server.light.ChunkLight.baseIndex(minY, minY + snap.sections().length * 16);
        buf.writeInt(snap.chunkX());
        buf.writeInt(snap.chunkZ());

        // 클라이언트가 쓰는 높이맵: VarInt 개수, {Heightmap.Types 번호, long[]} — 번호 순서
        Types.writeVarInt(buf, 3);
        writeHeightmap(buf, WORLD_SURFACE, snap.worldSurfaceHeightmap());
        writeHeightmap(buf, MOTION_BLOCKING, snap.heightmap());
        writeHeightmap(buf, MOTION_BLOCKING_NO_LEAVES, snap.noLeavesHeightmap());

        // 섹션 데이터(별도 버퍼 후 길이 prefix)
        ByteBuf data = Unpooled.buffer();
        for (ChunkSnapshot.Section s : snap.sections()) writeSection(data, s, blockDirectBits, biomeDirectBits);
        Types.writeVarInt(buf, data.readableBytes());
        buf.writeBytes(data);
        data.release();

        // 블록 엔티티: [byte packedXZ][short y][VarInt typeId][NBT tag-or-TAG_END]
        Types.writeVarInt(buf, snap.blockEntities().size());
        for (ChunkSnapshot.BlockEntitySnapshot be : snap.blockEntities()) {
            buf.writeByte(((be.localX() & 0xF) << 4) | (be.localZ() & 0xF));
            buf.writeShort(be.y());
            Types.writeVarInt(buf, be.typeId());
            NbtCompound tag = be.tag();
            if (tag == null) {
                buf.writeByte(0x00); // TAG_END = 빈 tag(vanilla null 관례)
            } else {
                new NbtWriter(buf).writeCompound(tag);
            }
        }

        // --- 라이트 --- (ClientboundLightUpdatePacketData: 모두 0 이면 empty 마스크, 아니면 데이터)
        byte[][] sky = snap.light() == null ? null : snap.light().sky();
        byte[][] blk = snap.light() == null ? null : snap.light().block();
        BitSet skyMask = new BitSet(LIGHT_SECTIONS), blockMask = new BitSet(LIGHT_SECTIONS), emptySky = new BitSet(LIGHT_SECTIONS), emptyBlock = new BitSet(LIGHT_SECTIONS);
        int skyEnd = hasSkyLight ? sentSkySections(snap, sky, lightBase) : 0;
        for (int i = 0; i < LIGHT_SECTIONS; i++) {
            if (sky == null) {
                if (i < skyEnd) skyMask.set(i);     // 빛이 없는 청크: 예전 동작(하늘빛 전부 15)
                continue;
            }
            if (i < skyEnd) {
                if (isZero(sky[lightBase + i])) emptySky.set(i); else skyMask.set(i);
            }
            if (isZero(blk[lightBase + i])) emptyBlock.set(i); else blockMask.set(i);
        }
        if (sky == null) emptyBlock.set(0, LIGHT_SECTIONS);
        LightUpdate.writeBitSet(buf, skyMask);
        LightUpdate.writeBitSet(buf, blockMask);
        LightUpdate.writeBitSet(buf, emptySky);
        LightUpdate.writeBitSet(buf, emptyBlock);
        writeLayers(buf, sky, skyMask, lightBase, LIGHT_SECTIONS);
        writeLayers(buf, blk, blockMask, lightBase, LIGHT_SECTIONS);
    }

    /**
     * 섹션 하나: 비공기 수 + 블록·바이옴 paletted container. T-015: 묶인 팔레트에서 바로(펼치지 않음). 펼친 배열만 있거나 직접 저장이면
     * 옛 경로 — 바이트는 같다. {@code !writeIndexed} 대체는 지금 도달하지 않는다(간접 저장소 비트 상한 = 와이어 간접 상한 8·3이라
     * 값 수가 한도를 못 넘는다) — 저장소 상한이 바뀔 때를 위한 안전장치.
     */
    public static void writeSection(ByteBuf data, ChunkSnapshot.Section s, int blockDirectBits, int biomeDirectBits) {
        data.writeShort(s.packetNonEmpty());   // 바닐라 LevelChunkSection.write: nonEmptyBlockCount 필드 값
        FirstSeenIndex bi = s.blockIndex();
        if (bi == null || !Palette.writeIndexed(data, bi, 4, 8)) Palette.write(data, s.blocks(), blockDirectBits, 4, 8);  // 블록
        FirstSeenIndex ci = s.biomeIndex();
        if (ci == null || !Palette.writeIndexed(data, ci, 1, 3)) Palette.write(data, s.biomes(), biomeDirectBits, 1, 3);  // 바이옴
    }

    /**
     * 하늘빛을 보낼 빛 섹션 수(아래에서부터). 가장 높은 블록 섹션의 바로 위 섹션보다 높고 끝까지 모두 15 인 층은 마스크에도 넣지 않는다 — 바닐라 서버에는
     * 블록에서 한 섹션 넘게 떨어진 하늘에 빛 층이 아예 없고(getDataLayerData 가 null), 클라이언트는 층이 없는 하늘을 15 로 읽는다.
     */
    private static int sentSkySections(ChunkSnapshot snap, byte[][] sky, int lightBase) {
        ChunkSnapshot.Section[] secs = snap.sections();
        int top = secs.length - 1;
        while (top >= 0 && secs[top].packetNonEmpty() == 0) top--;
        int end = secs.length + 2;                                    // 블록 섹션 k 는 빛 섹션 k + 1
        while (end > top + 3 && (sky == null || isFull(sky[lightBase + end - 1]))) end--;
        return end;
    }

    private static boolean isFull(byte[] a) {
        if (org.domi.furnace.server.light.ChunkLight.isKnownFull(a)) return true;
        if (org.domi.furnace.server.light.ChunkLight.isKnownZero(a)) return false;
        for (byte b : a) if (b != -1) return false;
        return true;
    }

    private static boolean isZero(byte[] a) {
        for (byte b : a) if (b != 0) return false;
        return true;
    }

    private static void writeLayers(ByteBuf buf, byte[][] layers, BitSet mask, int base, int count) {
        Types.writeVarInt(buf, mask.cardinality());
        for (int i = 0; i < count; i++) {
            if (!mask.get(i)) continue;
            Types.writeVarInt(buf, 2048);
            buf.writeBytes(layers == null ? FULL_SKYLIGHT : layers[base + i]);
        }
    }
}
