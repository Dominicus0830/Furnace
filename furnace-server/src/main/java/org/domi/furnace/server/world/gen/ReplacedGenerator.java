// 바꿔 끼운 생성기(12-16, Terra) — 서버 쪽 모양. 호환 계층은 api.internal.GeneratorInternals.Replacement 로 주고 plugin.GeneratorInternalsImpl 이 이것으로 옮긴다
// (서버 핵심 코드가 api.internal 에 기대지 않게 — docs/ops/adapter-boundary.md). 각 단계의 nativeStep 은 원래 생성기의 그 단계다.
package org.domi.furnace.server.world.gen;

import java.util.OptionalInt;
import java.util.Set;

public interface ReplacedGenerator {

    /** 만드는 중인 청크. 좌표는 월드 블록 좌표, 블록은 상태 번호. */
    interface StageChunk {
        int chunkX();

        int chunkZ();

        int minY();

        int height();

        int blockState(int x, int y, int z);

        void setBlockState(int x, int y, int z, int stateId);

        String biome(int quartX, int quartY, int quartZ);
    }

    /** quart 좌표의 바이옴 이름(레지스트리에 있는 이름 — 늦게 넣은 것 포함). */
    String noiseBiome(int quartX, int quartY, int quartZ);

    Set<String> possibleBiomes();

    default void fillFromNoise(StageChunk chunk, Runnable nativeStep) { nativeStep.run(); }

    default void buildSurface(StageChunk chunk, Runnable nativeStep) { nativeStep.run(); }

    default void applyCarvers(StageChunk chunk, Runnable nativeStep) { nativeStep.run(); }

    default void applyBiomeDecoration(int chunkX, int chunkZ, Runnable nativeStep) { nativeStep.run(); }

    default void spawnOriginalMobs(int chunkX, int chunkZ, Runnable nativeStep) { nativeStep.run(); }

    /** getBaseHeight(첫 빈 칸 y), heightmap 은 {@link org.domi.furnace.server.world.gen.structure.TerrainAccess} 의 HM_*. 비면 원래 생성기. */
    default OptionalInt baseHeight(int heightmap, int x, int z) { return OptionalInt.empty(); }

    /** getBaseColumn(생성기 최저 높이부터). null 이면 원래 생성기. */
    default int[] baseColumn(int x, int z) { return null; }
}
