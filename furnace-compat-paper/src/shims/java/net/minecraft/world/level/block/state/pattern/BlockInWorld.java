package net.minecraft.world.level.block.state.pattern;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 월드의 한 칸을 가리키는 값(Mojang 이름 shim) — 명령의 블록 조건이 시험하는 대상이다. 바닐라·Paper 와 같이 상태·블록 엔티티를 처음 읽을 때
 * 월드에서 가져와 붙들고(청크가 안 불러와졌고 loadChunks 가 거짓이면 상태는 null), getEntity·hasState 도 같다.
 */
class BlockInWorld {

    private final LevelReader level;
    private final BlockPos pos;
    private final boolean loadChunks;
    private BlockState state;
    private net.minecraft.world.level.block.entity.BlockEntity entity;
    private boolean cachedEntity;

    public BlockInWorld(LevelReader level, BlockPos pos, boolean loadChunks) {
        this.level = level;
        this.pos = pos.immutable();
        this.loadChunks = loadChunks;
    }

    public BlockState getState() {
        if (this.state == null && (this.loadChunks || this.level.hasChunkAt(this.pos))) this.state = this.level.getBlockState(this.pos);
        return this.state;
    }

    public net.minecraft.world.level.block.entity.BlockEntity getEntity() {
        if (this.entity == null && !this.cachedEntity) {
            this.entity = this.level.getBlockEntity(this.pos);
            this.cachedEntity = true;
        }
        return this.entity;
    }

    public static java.util.function.Predicate<BlockInWorld> hasState(java.util.function.Predicate<BlockState> predicate) {
        return b -> b != null && predicate.test(b.getState());
    }

    public LevelReader getLevel() { return this.level; }

    public BlockPos getPos() { return this.pos; }
}
