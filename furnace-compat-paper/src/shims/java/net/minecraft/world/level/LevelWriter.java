package net.minecraft.world.level;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/** 월드 쓰기(Mojang 이름, N2a). 플래그는 바닐라 Block.UPDATE_* 와 같은 뜻. */
interface LevelWriter {
    boolean setBlock(BlockPos pos, BlockState state, int flags, int maxUpdateDepth);

    default boolean setBlock(BlockPos pos, BlockState state, int flags) { return setBlock(pos, state, flags, 512); }

    boolean removeBlock(BlockPos pos, boolean moved);

    /** 바닐라 LevelWriter#destroyBlock(pos, drop): 부수는 엔티티 없이. */
    default boolean destroyBlock(BlockPos pos, boolean drop) { return destroyBlock(pos, drop, null); }

    /** 바닐라 LevelWriter#destroyBlock(pos, drop, entity): 깊이 512. */
    default boolean destroyBlock(BlockPos pos, boolean drop, net.minecraft.world.entity.Entity breakingEntity) {
        return destroyBlock(pos, drop, breakingEntity, 512);
    }

    /** 바닐라 LevelWriter#destroyBlock(4인자, T-211 3단계). */
    boolean destroyBlock(BlockPos pos, boolean drop, net.minecraft.world.entity.Entity breakingEntity, int maxUpdateDepth);

    /** Paper LevelWriter#addFreshEntity(entity): 기본은 못 넣음(false) — 서버 레벨이 덮어쓴다. Level 형식으로 부르는 플러그인 바이트코드가 이 자리로 온다. */
    default boolean addFreshEntity(net.minecraft.world.entity.Entity entity) { return false; }

    /** Paper LevelWriter#addFreshEntity(entity, reason): 기본 false, 서버 레벨이 덮어쓴다. */
    default boolean addFreshEntity(net.minecraft.world.entity.Entity entity, org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason reason) { return false; }
}
