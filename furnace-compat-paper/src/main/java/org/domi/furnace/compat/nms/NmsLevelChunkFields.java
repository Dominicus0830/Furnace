package org.domi.furnace.compat.nms;

import net.minecraft.world.level.chunk.LevelChunk;

/** 필드 리다이렉트 대상(명세 {@code =>} 줄): 손으로 쓴 {@code LevelChunk}·{@code LevelChunkSection} 이 들지 않는 Paper 공개 필드. */
public final class NmsLevelChunkFields {

    private NmsLevelChunkFields() {}

    public static boolean isPostProcessingDone(LevelChunk self) { return self.furnacePostProcessingDone(); }

    public static void isPostProcessingDone(LevelChunk self, boolean value) { self.furnacePostProcessingDone(value); }

    /** 무작위 틱을 받는 칸들: 읽을 때 구역을 훑어 만든다. */
    public static com.destroystokyo.paper.util.maplist.IBlockDataList tickingList(net.minecraft.world.level.chunk.LevelChunkSection self) { return self.furnaceTickingList(); }
}
