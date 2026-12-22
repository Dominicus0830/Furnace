// 데이터 팩이 월드 높이를 바꾼 차원의 빛: 같은 땅이면 월드가 위아래로 더 커도 빛이 같고, 빛 갱신 패킷(섹션 64개를 넘으면 마스크가 long 여러 개)과
// 저장·되읽기가 모든 섹션을 나른다.
package org.domi.furnace.server.light;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.LevelServices;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.play.LightUpdate;
import org.domi.furnace.server.world.BlockRegistry;
import org.domi.furnace.server.world.ChunkColumn;
import org.domi.furnace.server.world.ChunkSnapshot;
import org.domi.furnace.server.world.DimensionType;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.junit.jupiter.api.Test;

class TallWorldLightTest {
    private static final BlockRegistry REG = BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt");
    private static final int STONE = REG.defaultStateId("minecraft:stone"), AIR = REG.defaultStateId("minecraft:air");
    private static final int[] BLOCKS = {AIR, AIR, STONE, STONE, REG.defaultStateId("minecraft:glowstone"), REG.defaultStateId("minecraft:torch"),
            REG.defaultStateId("minecraft:oak_leaves"), REG.defaultStateId("minecraft:glass"), REG.defaultStateId("minecraft:oak_slab")};

    private static DimensionType type(int minY, int height) {
        return new DimensionType("minecraft:overworld", "minecraft:overworld", minY, height, height, true, false, false, true, 1.0, -1L,
                true, false, false, NoiseWorldSource.Dimension.OVERWORLD);
    }

    /** 3×3 청크 레벨. 클라이언트가 가진 빛을 청크 전송과 빛 갱신 패킷으로만 채운다. */
    private static final class Lvl extends ChunkLevel {
        final DimensionType type;
        final Map<Long, ChunkColumn> cols = new HashMap<>();
        final Map<Long, byte[][]> client = new HashMap<>();
        final int base, count;

        Lvl(DimensionType type) {
            super(1000000);
            this.type = type;
            base = ChunkLight.baseIndex(type.minY(), type.maxY());
            count = type.sectionCount() + 2;
            for (int cx = 0; cx < 3; cx++) for (int cz = 0; cz < 3; cz++) {
                ChunkColumn c = new ChunkColumn(0, REG.directBits(), ChunkColumn.DEFAULT_BIOME_DIRECT_BITS, type.minY(), type.sectionCount());
                Random r = new Random(cx * 31L + cz);
                for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    int h = 40 + r.nextInt(6);
                    for (int y = -64; y < h; y++) if (y == -64 || r.nextInt(5) != 0) c.setBlock(x, y, z, STONE);
                }
                for (int i = 0; i < 60; i++) c.setBlock(r.nextInt(16), -60 + r.nextInt(370), r.nextInt(16), BLOCKS[r.nextInt(BLOCKS.length)]);
                add(cx, cz, c);
            }
        }

        void add(int cx, int cz, ChunkColumn c) {
            ChunkLevel.precomputeLight(c, cx, cz, lightBedrockState(), true);
            cols.put(key(cx, cz), c);
            lightNewChunk(cx, cz);
            runLightUpdates();
            byte[][] l = new byte[2 * count][];
            for (int i = 0; i < count; i++) {
                l[i] = c.light().sky(base + i).clone();
                l[count + i] = c.light().block(base + i).clone();
            }
            client.put(key(cx, cz), l);
        }

        static long key(int x, int z) { return (long) x << 32 | (z & 0xFFFFFFFFL); }

        @Override protected ChunkColumn chunk(int x, int z) { return cols.get(key(x, z)); }

        @Override protected void markDirty(int x, int z) {}

        @Override protected void broadcastToChunk(int x, int z, Packet p) {}

        @Override protected void broadcastLightToChunk(int x, int z, Packet p) {
            LightUpdate u = (LightUpdate) p;
            byte[][] c = client.get(key(x, z));
            if (c == null) return;
            int si = 0, bi = 0;
            for (int i = 0; i < count; i++) {
                if (u.skyMask().get(i)) c[i] = u.skyData()[si++].clone();
                if (u.emptySkyMask().get(i)) c[i] = new byte[2048];
                if (u.blockMask().get(i)) c[count + i] = u.blockData()[bi++].clone();
                if (u.emptyBlockMask().get(i)) c[count + i] = new byte[2048];
            }
            assertEquals(List.of(si, bi), List.of(u.skyData().length, u.blockData().length));
        }

        @Override protected LevelServices services() {
            return new LevelServices.Delegating(LevelServices.DEFAULT) {
                @Override public DimensionType dimensionType() { return type; }
            };
        }

        int sky(int x, int y, int z) { return getSkyLight(new Pos(x, y, z)); }

        int block(int x, int y, int z) { return getBlockLight(new Pos(x, y, z)); }

        void assertClientInSync() {
            broadcastChanges();
            for (var e : cols.entrySet()) {
                ChunkLight l = e.getValue().light();
                byte[][] c = client.get(e.getKey());
                for (int i = 0; i < count; i++) {
                    assertArrayEquals(l.sky(base + i), c[i], "하늘빛 섹션 " + i);
                    assertArrayEquals(l.block(base + i), c[count + i], "블록빛 섹션 " + i);
                }
            }
        }
    }

    @Test
    void extraHeightDoesNotChangeLight() {
        Lvl normal = new Lvl(type(-64, 384)), tall = new Lvl(type(-1024, 2048));
        assertEquals(130, tall.count);
        same(normal, tall);
        Random r = new Random(5);
        for (int round = 0; round < 6; round++) {
            for (int i = 0; i < 25; i++) {
                Pos p = new Pos(r.nextInt(48), r.nextInt(4) == 0 ? 300 + r.nextInt(20) : -63 + r.nextInt(120), r.nextInt(48));
                int s = BLOCKS[r.nextInt(BLOCKS.length)];
                normal.setBlock(p, s, 3);
                tall.setBlock(p, s, 3);
            }
            normal.runLightUpdates();
            tall.runLightUpdates();
            same(normal, tall);
        }
        normal.assertClientInSync();
        tall.assertClientInSync();
    }

    private static void same(Lvl a, Lvl b) {
        for (int y = -64; y < 320; y++) for (int x = 0; x < 48; x++) for (int z = 0; z < 48; z++) {
            if (a.sky(x, y, z) != b.sky(x, y, z) || a.block(x, y, z) != b.block(x, y, z)) {
                fail(x + "," + y + "," + z + " 하늘 " + a.sky(x, y, z) + "/" + b.sky(x, y, z) + " 블록 " + a.block(x, y, z) + "/" + b.block(x, y, z));
            }
        }
        for (int y : new int[] {340, 700, 1023}) assertEquals(15, b.sky(20, y, 20));
    }

    /** 새로 생긴 높이에서도 빛이 퍼지고 가려지고, 패킷이 64번째를 넘는 섹션을 나른다. */
    @Test
    void lightWorksInTheAddedHeight() {
        Lvl l = new Lvl(type(-1024, 2048));
        Pos lamp = new Pos(16, 1000, 20), deep = new Pos(20, -1000, 20);
        l.setBlock(lamp, REG.defaultStateId("minecraft:glowstone"), 3);
        l.setBlock(deep, REG.defaultStateId("minecraft:glowstone"), 3);
        for (int x = 18; x < 30; x++) for (int z = 18; z < 30; z++) l.setBlock(new Pos(x, 900, z), STONE, 3);
        l.runLightUpdates();
        assertEquals(15, l.block(16, 1000, 20));
        assertEquals(12, l.block(13, 1000, 20), "이웃 청크로 번진다");
        assertEquals(11, l.block(20, -1004, 20));
        assertEquals(9, l.sky(23, 899, 23), "지붕 가장자리에서 여섯 칸 안");
        l.assertClientInSync();
        l.setBlock(lamp, AIR, 3);
        l.runLightUpdates();
        assertEquals(0, l.block(13, 1000, 20));
        l.assertClientInSync();
    }

    /** 저장 빛은 높이가 같을 때만 믿는다 — 위로만 커진 월드는 최저 높이가 같아도 다시 계산한다. */
    @Test
    void storedLightNeedsTheSameHeight() {
        Lvl l = new Lvl(type(-64, 384));
        ChunkColumn c = l.chunk(1, 1);
        var nbt = codec(-64, 24).toNbt(ChunkSnapshot.forSave(1, 1, c));
        ChunkColumn same = codec(-64, 24).fromNbt(nbt);
        assertTrue(same.lightStored());
        for (int i = 0; i < l.count; i++) assertArrayEquals(c.light().sky(l.base + i), same.light().sky(l.base + i));
        assertFalse(codec(-64, 40).fromNbt(nbt).lightStored(), "위로 커졌다");
        assertFalse(codec(-128, 28).fromNbt(nbt).lightStored(), "아래로 커졌다");
        assertFalse(codec(-64, 16).fromNbt(nbt).lightStored(), "위가 줄었다");
    }

    private static AnvilChunkCodec codec(int minY, int sections) { return new AnvilChunkCodec(REG, null, null, 0, minY, sections); }
}
