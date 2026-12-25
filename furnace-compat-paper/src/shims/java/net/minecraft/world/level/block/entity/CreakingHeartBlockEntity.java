package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 삐걱거리는 심장(1.21.3 겨울 실험 팩, Mojang 이름 shim) — 블록 엔티티 종류 {@code minecraft:creaking_heart}. 종류별 필드·메서드는 두지 않았고
 * 플러그인이 종류별 클래스로 가르는 {@code instanceof} 와 형변환이 돌게 하는 계층 자리다(저장은 {@link BlockEntity} 가 서버의 NBT 로 한다).
 */
class CreakingHeartBlockEntity {

    public CreakingHeartBlockEntity(BlockPos pos, BlockState state) { super(BlockEntityType.CREAKING_HEART, pos, state); }
}
