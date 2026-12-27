package net.minecraft.world.level.chunk;

import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LightLayer;

/** 바닐라: 빛 엔진이 계산할 청크를 주는 면(플러그인이 자기 엔진을 만들 때 구현한다). */
interface LightChunkGetter {

    /** 빛 계산에 쓸 청크, 없으면 null. */
    LightChunk getChunkForLighting(int chunkX, int chunkZ);

    /** 빛 구역 하나가 바뀌면 불린다. */
    default void onLightUpdate(LightLayer type, SectionPos pos) {}

    BlockGetter getLevel();
}
