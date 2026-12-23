// 생성기 덮어쓰기 다리(2026-12-16, Terra 지원). Paper 에서 플러그인이 ChunkMap.worldGenContext 의 생성기를 자기 NMS ChunkGenerator 로
// 바꿔 끼우는 길을 Furnace 서버의 생성 단계에 잇는다. 호환 계층 전용 불안정 다리다. 설계: docs/feature-parity/compat-nms-generator-swap-design-2026-12-16.md
package org.domi.furnace.api.internal;

import java.util.OptionalInt;
import java.util.Set;
import org.domi.furnace.api.world.World;

/**
 * 월드 생성기를 다른 생성기로 바꾼다. 바뀐 생성기는 단계마다 "원래 생성기의 그 단계"({@code nativeStep})를 받는다 — 바닐라에서 플러그인 생성기가
 * 원래 생성기 객체의 메서드를 부르는 자리다. 부르지 않으면 그 단계는 원래 생성기로 돌지 않는다.
 *
 * <p>구조물 위치 계산(동심원 위치·가능한 구조물 묶음)은 바닐라처럼 원래 생성기로 남는다(레벨이 만들 때 정한 생성기 상태).
 * 바뀐 생성기의 메서드는 생성 스레드 여럿에서 동시에 불린다.
 */
public interface GeneratorInternals {

    /** {@link Replacement#baseHeight} 의 하이트맵 종류: WORLD_SURFACE_WG. */
    int HEIGHTMAP_WORLD_SURFACE_WG = 0;
    /** {@link Replacement#baseHeight} 의 하이트맵 종류: OCEAN_FLOOR_WG. */
    int HEIGHTMAP_OCEAN_FLOOR_WG = 1;

    /** 만드는 중인 청크(바닐라 ProtoChunk 자리). 좌표는 월드 블록 좌표, 블록은 상태 번호. 그 청크를 만드는 스레드에서만 쓴다. */
    interface StageChunk {
        int chunkX();

        int chunkZ();

        /** 차원 최저 높이(바닐라 getMinBuildHeight). */
        int minY();

        /** 차원 높이(바닐라 getHeight). */
        int height();

        /** 그 칸의 블록 상태 번호(청크 밖·높이 밖은 공기). */
        int blockState(int x, int y, int z);

        /** 그 칸에 놓는다(청크 밖·높이 밖은 무시 — 바닐라 ProtoChunk 처럼). */
        void setBlockState(int x, int y, int z, int stateId);

        /** quart 좌표(블록 좌표 / 4)의 바이옴 이름(바닐라 getNoiseBiome). */
        String biome(int quartX, int quartY, int quartZ);
    }

    /**
     * 바꿔 끼운 생성기. 기본 메서드는 원래 생성기 그대로다(바닐라 ChunkGenerator 를 상속하고 덮지 않은 자리).
     * {@code nativeStep} 은 그 단계 동안만 유효하다.
     */
    interface Replacement {
        /** 바이옴 원천(바닐라 BiomeSource.getNoiseBiome): quart 좌표의 바이옴 이름. 레지스트리에 있는 이름이어야 한다(늦게 넣은 것 포함). */
        String noiseBiome(int quartX, int quartY, int quartZ);

        /** 바이옴 원천이 낼 수 있는 바이옴(바닐라 possibleBiomes) — /locate biome 등. */
        Set<String> possibleBiomes();

        default void fillFromNoise(StageChunk chunk, Runnable nativeStep) { nativeStep.run(); }

        default void buildSurface(StageChunk chunk, Runnable nativeStep) { nativeStep.run(); }

        default void applyCarvers(StageChunk chunk, Runnable nativeStep) { nativeStep.run(); }

        /** 장식(구조물 조각·지형지물·Bukkit populator). 원점 청크 좌표. */
        default void applyBiomeDecoration(int chunkX, int chunkZ, Runnable nativeStep) { nativeStep.run(); }

        default void spawnOriginalMobs(int chunkX, int chunkZ, Runnable nativeStep) { nativeStep.run(); }

        /** 바닐라 getBaseHeight(첫 빈 칸 y). 비어 있으면 원래 생성기. */
        default OptionalInt baseHeight(int heightmap, int x, int z) { return OptionalInt.empty(); }

        /** 바닐라 getBaseColumn: 최저 높이부터 위로 상태 번호. null 이면 원래 생성기. */
        default int[] baseColumn(int x, int z) { return null; }
    }

    /** 그 칸의 Beardifier 값(구조물 지형 맞춤 밀도, 바닐라 Beardifier.compute). */
    interface Beard {
        double compute(int x, int y, int z);
    }

    /** 월드의 생성기를 바꾼다(null 이면 원래대로). 이미 만든 청크는 그대로다 — 월드를 연 직후, 첫 청크를 만들기 전에 부른다. 노이즈 생성기가 아닌 월드는 거절. */
    void install(World world, Replacement generator);

    /** 지금 끼운 생성기(없으면 null — 노이즈 생성기가 아닌 월드도 null). */
    Replacement installed(World world);

    /** 원래 생성기의 getBaseHeight(첫 빈 칸 y). */
    int nativeBaseHeight(World world, int heightmap, int x, int z);

    /** 원래 생성기의 getBaseColumn 칸 하나(상태 번호). */
    int nativeBaseState(World world, int x, int y, int z);

    /** 원래 생성기의 바이옴 원천(quart 좌표 → 바이옴 이름). */
    String nativeNoiseBiome(World world, int quartX, int quartY, int quartZ);

    /** 원래 생성기의 바이옴 원천이 낼 수 있는 바이옴. */
    Set<String> nativePossibleBiomes(World world);

    /** 이 월드가 쓰는 구조물 묶음을 평지 설정이 골랐으면(structure_overrides) 그 이름들, 고르지 않았으면 null(등록된 것 전부). */
    default Set<String> structureSets(World world) { throw new UnsupportedOperationException("structureSets"); }

    /**
     * 평지 월드의 설정(바닐라 FlatLevelGeneratorSettings). 평지 생성기가 아니면 null.
     *
     * @param layers         아래부터 쌓는 층
     * @param features       바이옴의 지형지물을 놓는가
     * @param structureSets  고른 구조물 묶음, 고르지 않았으면 null(등록된 것 전부)
     */
    record FlatSettings(java.util.List<FlatLayer> layers, String biome, boolean features, boolean lakes, java.util.List<String> structureSets) {}

    /** 평지의 층 하나(블록 이름, 두께). */
    record FlatLayer(String block, int height) {}

    /** 이 월드의 평지 설정({@link FlatSettings}). */
    default FlatSettings flatSettings(World world) { throw new UnsupportedOperationException("flatSettings"); }

    /** 생성기 높이(바닐라 getGenDepth). */
    int genDepth(World world);

    /** 생성기 해수면(바닐라 getSeaLevel). */
    int seaLevel(World world);

    /** 생성기 최저 높이(바닐라 getMinY). */
    int minY(World world);

    /** 바닐라 Beardifier.forStructuresInChunk: 그 청크에 닿는 지형 맞춤 구조물이 없으면 값이 늘 0 인 것. */
    Beard beardifier(World world, int chunkX, int chunkZ);

    /** {@link #structurePresence} 의 답: 그 청크에 그 구조물의 시작점이 없다. */
    int STRUCTURE_ABSENT = 0;
    /** 이미 만들어진(저장됐거나 불러온) 시작점이 있다. */
    int STRUCTURE_PRESENT = 1;
    /** 아직 만들어지지 않았고, 만들면 생길 자리다. */
    int STRUCTURE_EXPECTED = 2;

    /**
     * 바닐라 {@code StructureCheck.checkStart}: 그 청크에 그 구조물의 시작점이 있는가. skipReferenced 면 탐험 지도가 이미 가리킨 시작점은 없는 것으로 친다. 아무 스레드
     * (저장된 청크를 읽을 수 있다).
     */
    int structurePresence(World world, String structure, int chunkX, int chunkZ, boolean skipReferenced);

    /** 바닐라 {@code StructureCheck.incrementReference}: 그 시작점을 탐험 지도가 가리킨 것으로 적는다. 이미 적혀 있으면 false. */
    boolean addStructureReference(World world, String structure, int chunkX, int chunkZ);
}
