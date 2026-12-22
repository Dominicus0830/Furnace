package net.minecraft.world.level.chunk;

import java.util.Arrays;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.world.World;
import org.domi.furnace.compat.nms.NmsChunks;

/**
 * 아직 만들지 않은 청크(바닐라: 저장된 적 없는 자리를 EMPTY 단계로 불러오면 받는 빈 {@code ProtoChunk}). 단계는 EMPTY, 블록은 공기, 채운 하이트맵은 없다.
 * 쓰기는 이 객체에만 남는다 — 월드 생성으로 이어지지 않는다.
 */
public final class FurnaceUngeneratedChunk extends ProtoChunk {

    public FurnaceUngeneratedChunk(World world, int chunkX, int chunkZ) {
        super(world, chunkX, chunkZ, new AirView(NmsChunks.bridge().minY(world), NmsChunks.bridge().height(world) >> 4));
        heightmaps.clear();
    }

    @Override
    public ChunkStatus getPersistedStatus() { return ChunkStatus.EMPTY; }

    /** 공기뿐인 내용(바이옴은 바닐라 새 섹션처럼 평원). */
    private record AirView(int minY, int sectionCount) implements ChunkInternals.ChunkView {
        @Override public long version() { return 1L; }

        @Override public Object loadToken() { return this; }

        @Override public long contentStamp() { return 1L; }

        @Override public int stateId(int x, int y, int z) { return 0; }

        @Override public int vanillaStateId(int x, int y, int z) { return 0; }

        @Override public int[] sectionStates(int sectionIndex) { return new int[4096]; }

        @Override public int sectionNonAir(int sectionIndex) { return 0; }

        @Override public int[] sectionCounts(int sectionIndex) { return new int[3]; }

        @Override public int sectionRandomTickingParts(int sectionIndex) { return 0; }

        @Override
        public int[] sectionBiomes(int sectionIndex) {
            int[] out = new int[64];
            Arrays.fill(out, NmsChunks.biomeId(NmsChunks.biome("minecraft:plains")));
            return out;
        }

        @Override public int firstAvailable(String heightmap, int localX, int localZ) { return minY; }

        @Override public long[] blockEntityPositions() { return new long[0]; }

        @Override public boolean lightReady() { return false; }

        @Override public int light(boolean sky, int x, int y, int z) { return -1; }

        @Override public byte[] lightLayer(boolean sky, int sectionY) { return null; }
    }
}
