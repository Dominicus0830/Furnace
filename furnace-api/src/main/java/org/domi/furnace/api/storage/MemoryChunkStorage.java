// 메모리에만 두는 청크 백엔드(미니게임 임시 월드·시험용). 서버가 멈추면 사라진다. 템플릿 월드를 빠르게 복제할 때는 copyOf 로 시작한다.
package org.domi.furnace.api.storage;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** {@link ChunkStorage} 의 가장 단순한 구현: 종류·좌표 → 바이트를 메모리 맵에 둔다. 스레드 안전. */
public final class MemoryChunkStorage implements ChunkStorage {

    private record Key(Kind kind, int x, int z) {}

    private final Map<Key, byte[]> data = new ConcurrentHashMap<>();

    public MemoryChunkStorage() {}

    /** 다른 메모리 백엔드의 지금 내용을 복사해 시작한다(바이트 배열은 나눠 쓴다 — 서버는 받은 배열을 고치지 않는다). */
    public static MemoryChunkStorage copyOf(MemoryChunkStorage template) {
        MemoryChunkStorage m = new MemoryChunkStorage();
        m.data.putAll(template.data);
        return m;
    }

    @Override
    public byte[] read(Kind kind, int chunkX, int chunkZ) { return data.get(new Key(kind, chunkX, chunkZ)); }

    @Override
    public void write(Kind kind, int chunkX, int chunkZ, byte[] nbt) {
        java.util.Objects.requireNonNull(nbt, "nbt");
        data.put(new Key(kind, chunkX, chunkZ), nbt);
    }

    @Override
    public void delete(Kind kind, int chunkX, int chunkZ) { data.remove(new Key(kind, chunkX, chunkZ)); }

    @Override
    public boolean contains(Kind kind, int chunkX, int chunkZ) { return data.containsKey(new Key(kind, chunkX, chunkZ)); }

    /** 그 종류로 든 청크 수. */
    public int size(Kind kind) {
        int n = 0;
        for (Key k : data.keySet()) if (k.kind() == kind) n++;
        return n;
    }
}
