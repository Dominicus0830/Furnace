package net.minecraft.world.level;

import net.minecraft.world.level.chunk.ChunkSource;

/** 월드 읽기·쓰기(Mojang 이름, N2a). T-211: 바닐라 추상 메서드 중 난수원·서버 레벨(CraftBukkit 이 더한 getMinecraftWorld). */
interface LevelAccessor {
    ChunkSource getChunkSource();

    /** 바닐라 LevelAccessor#hasChunk: 공급원에 묻는다(서버 레벨은 Level 이 직접 답한다). */
    @Override
    default boolean hasChunk(int x, int z) { return getChunkSource().hasChunk(x, z); }

    /** 바닐라 LevelAccessor#getCurrentDifficultyAt(T-211 3단계). */
    net.minecraft.world.DifficultyInstance getCurrentDifficultyAt(net.minecraft.core.BlockPos pos);

    /** 바닐라 LevelAccessor#getRandom. */
    net.minecraft.util.RandomSource getRandom();

    /** 바닐라 LevelAccessor#blockUpdated: 기본은 아무것도 하지 않는다(지형 생성 레벨). 서버 레벨은 이웃 갱신(Level). */
    default void blockUpdated(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.Block block) {}

    /**
     * 바닐라 LevelAccessor#dayTime: {@code getLevelData().getDayTime()}. shim 에는 레벨 데이터가 없어 레벨이 직접 답한다 — 서버 레벨은 그 월드의 하루 시각,
     * Paper 의 populator 는 감싼 레벨의 것, DummyGeneratorAccess 는 Paper 처럼 던진다. 그 밖의 레벨은 {@code getLevelData} 를 고쳐 쓴 것을 따라갈 수 없다.
     */
    default long dayTime() {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("LevelAccessor#dayTime", "the level (" + getClass().getName() + ") has no level data in the shim");
    }

    /** 바닐라 LevelTimeAccess#getMoonBrightness: {@code DimensionType.MOON_BRIGHTNESS_PER_PHASE[dimensionType().moonPhase(dayTime())]}. */
    default float getMoonBrightness() { return net.minecraft.world.level.dimension.DimensionType.MOON_BRIGHTNESS_PER_PHASE[dimensionType().moonPhase(dayTime())]; }

    /** CraftBukkit LevelAccessor#getMinecraftWorld: 이 레벨이 속한 서버 레벨. */
    net.minecraft.server.level.ServerLevel getMinecraftWorld();
}
