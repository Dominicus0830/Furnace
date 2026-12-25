package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 삐걱거리는 심장(1.21.3 겨울 실험 팩, Mojang 이름 shim) — 블록 엔티티 종류 {@code minecraft:creaking_heart}. 값은 서버 심장에서 읽고 쓴다
 * ({@code NmsCreakingHeart}).
 */
class CreakingHeartBlockEntity {

    public CreakingHeartBlockEntity(BlockPos pos, BlockState state) { super(BlockEntityType.CREAKING_HEART, pos, state); }
}
