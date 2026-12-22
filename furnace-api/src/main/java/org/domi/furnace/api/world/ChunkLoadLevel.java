// 청크의 로드 단계(바닐라 FullChunkStatus + 안 올라옴). {@link World#chunkLoadLevelNow}.
package org.domi.furnace.api.world;

public enum ChunkLoadLevel {
    /** 메모리에 없다. */
    UNLOADED,
    /** 올라와 있지만 게임 로직을 돌리지 않는다. */
    INACCESSIBLE,
    /** 가장자리: 읽고 쓸 수 있지만 엔티티·블록 틱이 없다. */
    BORDER,
    /** 블록 틱까지. */
    TICKING,
    /** 엔티티 틱까지. */
    ENTITY_TICKING
}
