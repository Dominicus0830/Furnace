package net.minecraft.world.level.block.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 바닐라 ShulkerBoxBlockEntity(Mojang 이름 shim, N2b-6) — 블록 엔티티 종류 {@code minecraft:shulker_box}. 종류별 필드·메서드는 두지 않았고
 * 플러그인이 종류별 클래스로 가르는 {@code instanceof} 와 형변환이 돌게 하는 계층 자리다(저장은 {@link BlockEntity} 가 서버의 NBT 로 한다).
 */
class ShulkerBoxBlockEntity {

    public ShulkerBoxBlockEntity(BlockPos pos, BlockState state) { this(BlockEntityType.furnaceOf("minecraft:shulker_box"), pos, state); }

    /** 바닐라 생성자: 색은 블록 상태와 상관없이 받은 값이다(null 은 물들이지 않은 것). */
    public ShulkerBoxBlockEntity(DyeColor color, BlockPos pos, BlockState state) {
        this(pos, state);
        furnaceOwn("color", () -> color);
    }

    /** 하위 종류가 쓴다(바닐라는 ShulkerBoxBlockEntity 이 종류를 받는 생성자를 둔다). */
    protected ShulkerBoxBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }
}
