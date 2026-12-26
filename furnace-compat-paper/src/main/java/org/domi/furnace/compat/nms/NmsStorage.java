package org.domi.furnace.compat.nms;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtBridge;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import org.domi.furnace.api.internal.ChunkInternals;

/** 디스크에 저장된 청크 NBT 읽기·쓰기(NMS shim 5e — 바닐라 ChunkStorage#read, Paper RegionFileIOThread). 종류 번호는 {@link ChunkInternals#STORED_CHUNK} 차례. */
public final class NmsStorage {

    private NmsStorage() {}

    /**
     * 그 레벨의 저장된 NBT(없으면 null). 읽기 실패는 원인(IOException 등)을 담은 CompletionException 으로 끝난다. 기다리지 않는다.
     * 결과는 서버 비동기 일꾼({@link org.domi.furnace.api.Furnace#asyncExecutor()})에서 낸다 — 뒤에 붙는 플러그인 콜백이 저장도 맡는 IO 차례를 쥐지 않게
     * (느린 콜백이 저장을 밀거나, 콜백 안에서 같은 차례의 읽기를 기다려 교착하지 않게).
     */
    public static CompletableFuture<CompoundTag> read(Object level, int kind, int chunkX, int chunkZ, String what) {
        var w = NmsEffects.world(level, what);
        var own = level instanceof ServerLevel sl ? NmsLevelStorages.own(sl, kind) : null;
        if (own != null) {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    synchronized (own) { return NmsLevelStorages.disk(() -> own.read(new ChunkPos(chunkX, chunkZ))); }
                } catch (IOException e) {
                    throw new CompletionException(e);
                }
            }, org.domi.furnace.api.Furnace.server().asyncExecutor());
        }
        return NmsChunks.bridge().storedNbt(w, kind, chunkX, chunkZ).handleAsync((t, e) -> {
            if (e != null) throw new CompletionException(unwrap(e));
            return t == null ? null : (CompoundTag) NbtBridge.fromFurnace(t);
        }, org.domi.furnace.api.Furnace.server().asyncExecutor());
    }

    /**
     * 그 레벨의 저장된 NBT 를 바꾼다(null 이면 지운다 — 바닐라 RegionFileStorage#write). 서버의 IO 차례에서 앞선 저장 뒤에 쓰며, 뒤에 부른 읽기는 이 값을 본다. 올라와 있는
     * 청크는 바뀌지 않고 서버의 다음 저장이 다시 덮는다(Paper 와 같다). tag 는 부른 스레드에서 바이트로 만든다. 기다리지 않는다.
     */
    public static CompletableFuture<Void> write(ServerLevel level, int kind, int chunkX, int chunkZ, CompoundTag tag, String what) {
        var w = NmsEffects.world(level, what);
        try {
            var own = NmsLevelStorages.own(level, kind);
            if (own != null) {
                synchronized (own) { own.furnaceWrite(new ChunkPos(chunkX, chunkZ), tag); }
                return CompletableFuture.completedFuture(null);
            }
            byte[] bytes = null;
            if (tag != null) {
                var out = new ByteArrayOutputStream(8096);
                NbtIo.write(tag, new DataOutputStream(out));
                bytes = out.toByteArray();
            }
            return NmsChunks.bridge().writeStoredBytes(w, kind, chunkX, chunkZ, bytes);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    /** 지금까지 넣은 읽기·쓰기가 끝날 때까지 기다린다(모든 월드 — Paper RegionFileIOThread#flush). */
    public static void barrier() throws IOException {
        for (var w : org.domi.furnace.api.Furnace.server().worlds()) NmsLevelStorages.await(NmsChunks.bridge().storedBarrier(w));
    }

    /** CompletionException·UncheckedIOException 껍질을 벗긴 원인. */
    public static Throwable unwrap(Throwable e) {
        while ((e instanceof CompletionException || e instanceof java.io.UncheckedIOException) && e.getCause() != null) e = e.getCause();
        return e;
    }
}
