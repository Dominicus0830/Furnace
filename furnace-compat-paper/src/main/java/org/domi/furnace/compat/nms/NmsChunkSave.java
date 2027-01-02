package org.domi.furnace.compat.nms;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;

/**
 * {@code SerializableChunkData.copyOf} 의 연결 대상(Dynmap 류가 {@code copyOf(level, chunk).write()} 로 로드된 청크를 NBT 로 읽는다): {@code copyOf} 는 로드된 청크를 서버가 디스크에
 * 쓰는 꼴 그대로 직렬화한 것(서버 Anvil 코덱 — 바닐라 {@code region/} 파일의 청크 NBT 와 같은 키)을 바닐라 {@code parse} 로 읽어 만든다. 그 청크를 가진 region 스레드가
 * 아니면 주인에게 넘겨 기다린다({@link NmsOwner}). 나머지 멤버는 Paper 몸통이다.
 * <b>Paper 와 다른 점</b>: 로드돼 있지 않은 청크(생성 중 포함)는 직렬화하지 못한다 — IllegalStateException.
 */
public final class NmsChunkSave {

    private NmsChunkSave() {}

    @org.domi.furnace.compat.nms.link.LinkTarget(check = "read=any")
    public static SerializableChunkData copyOf(ServerLevel level, ChunkAccess chunk) {
        return SerializableChunkData.parse(level, net.minecraft.world.level.chunk.PalettedContainerFactory.create(level.registryAccess()), loadedTag(level, chunk));
    }

    /** 로드된 청크를 서버가 디스크에 쓰는 모양의 NBT 로 읽는다(주인 스레드가 아니면 빌린다). */
    static CompoundTag loadedTag(ServerLevel level, ChunkAccess chunk) {
        var w = level.getWorld().furnaceHandle();
        ChunkPos p = chunk.getPos();
        var tag = NmsOwner.call(w, p.getMinBlockX(), NmsOwner.CHUNK_LEVEL, p.getMinBlockZ(), "SerializableChunkData#copyOf",
                () -> NmsChunks.bridge().loadedChunkNbtNow(w, p.x, p.z));
        if (tag == null) throw new IllegalStateException("SerializableChunkData#copyOf: chunk " + p + " is not loaded (Furnace serializes only loaded chunks)");
        return (CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(tag);
    }
}
