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

    /** 둘레 3×3 청크에 이미 담긴 생성 엔티티 NBT 를 꺼낸다(청크에서는 빠진다 — 남길 것은 {@link #addEntity} 로 다시 담는다). */
    default java.util.List<org.domi.furnace.api.nbt.NbtCompound> takeEntities() { throw new UnsupportedOperationException("takeEntities"); }
}
