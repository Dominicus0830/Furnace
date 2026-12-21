// 메모리에만 두는 플레이어 백엔드(시험·임시 서버용). 서버가 멈추면 사라진다.
package org.domi.furnace.api.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** {@link PlayerStorage} 의 가장 단순한 구현: 종류·UUID → 바이트. 스레드 안전. */
public final class MemoryPlayerStorage implements PlayerStorage {

    private record Key(Kind kind, UUID player) {}

    private final Map<Key, byte[]> data = new ConcurrentHashMap<>();
    private final Map<Key, Long> written = new ConcurrentHashMap<>();

    @Override
    public byte[] read(Kind kind, UUID player) { return data.get(new Key(kind, player)); }

    @Override
    public void write(Kind kind, UUID player, byte[] bytes) {
        java.util.Objects.requireNonNull(bytes, "data");
        Key k = new Key(kind, player);
        data.put(k, bytes);
        written.put(k, System.currentTimeMillis());
    }

    @Override
    public List<UUID> list(Kind kind) {
        List<UUID> out = new ArrayList<>();
        for (Key k : data.keySet()) if (k.kind() == kind) out.add(k.player());
        return out;
    }

    @Override
    public boolean contains(Kind kind, UUID player) { return data.containsKey(new Key(kind, player)); }

    @Override
    public long lastModified(Kind kind, UUID player) { return written.getOrDefault(new Key(kind, player), 0L); }
}
