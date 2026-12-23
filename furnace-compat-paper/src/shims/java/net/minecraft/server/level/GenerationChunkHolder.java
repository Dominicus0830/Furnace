package net.minecraft.server.level;

import net.minecraft.world.level.ChunkPos;

/**
 * 바닐라 청크 자리의 생성 쪽 절반(Mojang 이름 shim, 2026-12-22). Paper(Moonrise)처럼 자리만 쥐고, 단계·청크 조회는 전체 껍데기의 Paper 몸통이
 * {@code moonrise$getRealChunkHolder()} 로 묻는다. 바닐라 생성 작업 줄(applyStep 등)은 Paper 에서도 쓰지 않는다.
 */
class GenerationChunkHolder {

    protected final ChunkPos pos;

    public GenerationChunkHolder(ChunkPos pos) { this.pos = pos; }

    public ChunkPos getPos() { return pos; }
}
