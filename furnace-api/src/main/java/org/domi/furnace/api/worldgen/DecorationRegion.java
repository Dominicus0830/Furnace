// 장식 단계 훅이 받는 영역. 바닐라 WorldGenRegion 과 같은 범위로, 중심(origin) 청크 둘레 5×5 청크를 읽고 둘레 3×3 청크에 쓴다.
// 좌표는 월드 블록 좌표. 생성 스레드에서 불리고, 훅이 끝나면 더 쓸 수 없다.
package org.domi.furnace.api.worldgen;

import org.domi.furnace.api.world.BlockData;

public interface DecorationRegion {

    /** 차원 키. */
    String world();

    /** 장식하는 청크(바닐라 장식 원점). */
    int originChunkX();

    int originChunkZ();

    /** 그 월드의 생성 시드. */
    long seed();

    /**
     * 바닐라 장식 씨앗(WorldgenRandom.setDecorationSeed(seed, originX*16, originZ*16) 의 값). 이 값으로 난수를 만들면
     * 같은 시드·같은 청크에서 늘 같은 결과가 나온다.
     */
    long decorationSeed();

    int minY();

    int maxY();

    /** 읽을 수 있는 칸인가(중심 둘레 5×5 청크, 높이 안). */
    boolean canRead(int x, int y, int z);

    /** 쓸 수 있는 칸인가(중심 둘레 3×3 청크, 높이 안). */
    boolean canWrite(int x, int y, int z);

    /** 읽을 수 없는 칸이면 공기. */
    BlockData block(int x, int y, int z);

    String blockType(int x, int y, int z);

    /**
     * 블록을 놓는다(이웃 갱신·물리 없음). 쓸 수 없는 칸이면 아무것도 하지 않고 false.
     *
     * @throws IllegalArgumentException 모르는 블록·속성
     */
    boolean setBlock(int x, int y, int z, BlockData data);

    /** 그 칸의 바이옴 키. 읽을 수 없으면 null. */
    String biome(int x, int y, int z);

    /**
     * 그 열의 높이맵 값 — 바닐라 WorldGenRegion#getHeight 처럼 조건에 맞는 맨 위 블록 y + 1(다 비면 minY()). 읽을 수 없는 열이면 minY().
     * WG 높이맵은 카버 단계 뒤 굳은 값이다(바닐라와 같다).
     */
    default int height(GenerationHeightmap heightmap, int x, int z) { throw new UnsupportedOperationException("height"); }

    /** 그 열에서 공기가 아닌 가장 높은 블록 y(읽을 수 없거나 다 공기면 minY() - 1). */
    int highestBlockY(int x, int z);

    /**
     * 플러그인이 이 영역에 소환할 생물을 만든다 — Paper CraftLimitedRegion#spawn 의 앞 절반: 종류를 만들어 그 자리·방향으로 옮기고(absMoveTo·머리 방향),
     * randomize 면 몹 finalizeSpawn(COMMAND). 난수·난이도는 이 장식의 레벨 난수·지역 난이도(WorldGenRegion)다. 아직 청크에 넣지 않은 저장 NBT
     * ("id"·Pos 포함)를 돌려준다 — 넣기는 {@link #addEntity}. 생물이 아니거나 서버가 만들 수 없는 종류면 null.
     */
    default org.domi.furnace.api.nbt.NbtCompound createEntity(String type, double x, double y, double z, float yaw, float pitch, boolean randomize) {
        throw new UnsupportedOperationException("createEntity");
    }

    /**
     * 엔티티 저장 NBT("id"·Pos 포함)를 그 칸 청크에 넣는다 — WorldGenRegion.addFreshEntityWithPassengers(생성 중 청크는 NBT 로 담아 두었다가
     * 청크가 올라올 때 엔티티가 된다). 쓰기 영역 밖이면 false.
     */
    default boolean addEntity(org.domi.furnace.api.nbt.NbtCompound entity) { throw new UnsupportedOperationException("addEntity"); }

    // ---- 아래는 Paper LimitedRegion 이 하는 나머지 일(바이옴 바꾸기·블록 엔티티·예약 틱·feature·충돌)

    /** 바닐라 BiomeManager#getBiome 처럼 확대 지터를 거친 바이옴 키. 읽을 수 없으면 null. */
    default String computedBiome(int x, int y, int z) { throw new UnsupportedOperationException("computedBiome"); }

    /** 그 칸이 든 바이옴 칸(4×4×4)을 바꾼다. 쓸 수 없는 칸이면 false. */
    default boolean setBiome(int x, int y, int z, String biome) { throw new UnsupportedOperationException("setBiome"); }

    /** 생성 중에 남긴 그 칸 블록 엔티티 NBT(상자 loot table 등). 남긴 것이 없으면 null. */
    default org.domi.furnace.api.nbt.NbtCompound blockEntity(int x, int y, int z) { throw new UnsupportedOperationException("blockEntity"); }

    /** 그 칸 블록 엔티티 내용을 남긴다(청크가 올라올 때 블록 엔티티가 된다). 쓸 수 없는 칸이면 false. */
    default boolean setBlockEntity(int x, int y, int z, org.domi.furnace.api.nbt.NbtCompound nbt) { throw new UnsupportedOperationException("setBlockEntity"); }

    /** 중심 청크에서 블록 엔티티가 있는 칸. */
    default java.util.List<org.domi.furnace.api.world.BlockPos> blockEntityPositions() { throw new UnsupportedOperationException("blockEntityPositions"); }

    /** 그 칸 블록의 예약 틱(청크가 올라온 뒤 돈다). 쓸 수 없는 칸이면 false. */
    default boolean scheduleBlockTick(int x, int y, int z) { throw new UnsupportedOperationException("scheduleBlockTick"); }

    /** 그 칸 유체의 예약 틱(유체가 없으면 아무것도 안 한다). 쓸 수 없는 칸이면 false. */
    default boolean scheduleFluidTick(int x, int y, int z) { throw new UnsupportedOperationException("scheduleFluidTick"); }

    /** 쓰기 영역 청크에 담아 둔 엔티티 NBT 를 꺼내 간다(돌려받은 쪽이 {@link #addEntity} 로 다시 넣어야 남는다). */
    default java.util.List<org.domi.furnace.api.nbt.NbtCompound> takeEntities() { throw new UnsupportedOperationException("takeEntities"); }

    /**
     * configured feature 를 이 영역에서 놓는다(쓰기 범위 그대로). {@code minecraft:chorus_plant} 는 바닐라 후렴 꽃의 지형 생성이다.
     *
     * @param dryRun 참이면 영역은 바꾸지 않고 쓸 블록만 돌려준다
     * @return 쓴(쓸) 칸과 마지막 블록(쓴 순서). 놓지 못했으면 null
     * @throws IllegalArgumentException 모르는 feature
     */
    default java.util.Map<org.domi.furnace.api.world.BlockPos, BlockData> placeFeature(String feature, java.util.Random random, int x, int y, int z, boolean dryRun) {
        throw new UnsupportedOperationException("placeFeature");
    }

    /** 두 점 사이를 충돌 모양이 막지 않는가(바닐라 ClipContext COLLIDER·NONE). */
    default boolean lineOfSight(double fromX, double fromY, double fromZ, double toX, double toY, double toZ) {
        throw new UnsupportedOperationException("lineOfSight");
    }

    /** 상자가 블록 충돌 모양과 겹치는가. */
    default boolean collides(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        throw new UnsupportedOperationException("collides");
    }
}
