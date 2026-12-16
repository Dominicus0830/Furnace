package net.minecraft.world.level.chunk.storage;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.domi.furnace.compat.nms.NmsChunks;
import org.domi.furnace.compat.nms.NmsOwner;

/**
 * 바닐라 {@code ChunkSerializer}(Mojang 이름 shim — Dynmap 류가 로드된 청크를 NBT 로 읽는다): {@code write} 는 로드된 청크를 서버가 디스크에 쓰는 꼴 그대로 직렬화한다
 * (서버 Anvil 코덱 — 바닐라 {@code region/} 파일의 청크 NBT 와 같은 키). 그 청크를 가진 region 스레드가 아니면 주인에게 넘겨 기다린다({@link NmsOwner}).
 * <b>Paper 와 다른 점</b>: 로드돼 있지 않은 청크(생성 중 포함)는 직렬화하지 못한다 — IllegalStateException. {@code read}(NBT → 생성 중 청크)는 Furnace 가 청크를 자체 방식으로 만들어 없다.
 */
class ChunkSerializer {

    public static CompoundTag write(ServerLevel level, ChunkAccess chunk) {
        var w = level.getWorld().furnaceHandle();
        ChunkPos p = chunk.getPos();
        var tag = NmsOwner.call(w, p.getMinBlockX(), NmsOwner.CHUNK_LEVEL, p.getMinBlockZ(), "ChunkSerializer#write",
                () -> NmsChunks.bridge().loadedChunkNbtNow(w, p.x, p.z));
        if (tag == null) throw new IllegalStateException("ChunkSerializer#write: chunk " + p + " is not loaded (Furnace serializes only loaded chunks)");
        return (CompoundTag) net.minecraft.nbt.NbtBridge.fromFurnace(tag);
    }
}
