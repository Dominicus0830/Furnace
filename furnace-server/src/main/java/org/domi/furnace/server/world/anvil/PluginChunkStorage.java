// 플러그인 저장 백엔드(API ChunkStorage) 하나를 한 월드의 세 저장소(region·entities·poi)에 붙인 것. RegionFileStore 가 백엔드가 붙어 있으면
// .mca 대신 이것을 부른다. 읽기 실패는 몇 번 다시 해 보고 StorageBackendException(새로 생성 안 함), 쓰기 실패는 IOException(바닐라 쓰기 실패와 같은 재시도).
// 세 저장소가 모두 닫히면 백엔드를 한 번 닫는다.
package org.domi.furnace.server.world.anvil;

import java.io.IOException;
import org.domi.furnace.api.storage.ChunkStorage;
import org.domi.furnace.api.storage.WorldStorageContext;
import org.domi.furnace.api.storage.WorldStorageProvider;
import org.domi.furnace.server.i18n.Lang;

public final class PluginChunkStorage {

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PluginChunkStorage.class);

    /** 읽기를 다시 해 보기 전 기다림(ms). 시험이 줄인다. */
    static long[] readRetryBackoffMs = {50, 250, 1000};

    private final String key;
    private final ChunkStorage backend;
    private final WorldStorageContext context;
    private final java.util.concurrent.atomic.AtomicInteger open = new java.util.concurrent.atomic.AtomicInteger();
    private final java.util.concurrent.atomic.AtomicBoolean closed = new java.util.concurrent.atomic.AtomicBoolean();

    private PluginChunkStorage(String key, ChunkStorage backend, WorldStorageContext context) {
        this.key = key;
        this.backend = backend;
        this.context = context;
    }

    /** 공급자로 그 월드의 백엔드를 연다. 공급자가 던지거나 null 을 주면 IOException(월드를 열지 않는다). */
    public static PluginChunkStorage open(String key, WorldStorageProvider provider, WorldStorageContext context) throws IOException {
        ChunkStorage s;
        try {
            s = provider.open(context);
        } catch (IOException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed to open " + context.levelKey(), e);
        }
        if (s == null) throw new IOException("storage backend " + key + " returned no storage for " + context.levelKey());
        LOG.info(Lang.t("storage.world-opened", context.worldName(), context.levelKey(), key));
        return new PluginChunkStorage(key, s, context);
    }

    /** 이미 만든 백엔드를 감싼다(시험·서버 안). */
    public static PluginChunkStorage of(String key, ChunkStorage backend, WorldStorageContext context) {
        return new PluginChunkStorage(key, java.util.Objects.requireNonNull(backend, "backend"), context);
    }

    /** 세 저장소(region·entities·poi)에 붙인다. 각 저장소가 닫힐 때 하나씩 풀고, 모두 풀리면 백엔드를 닫는다. */
    public void bind(RegionFileStore chunks, RegionFileStore entities, RegionFileStore poi) {
        bindOne(chunks, ChunkStorage.Kind.CHUNK);
        bindOne(entities, ChunkStorage.Kind.ENTITIES);
        bindOne(poi, ChunkStorage.Kind.POI);
    }

    private void bindOne(RegionFileStore store, ChunkStorage.Kind kind) {
        if (store == null) return;
        store.bindBackend(this, kind);
        open.incrementAndGet();
    }

    public String key() { return key; }

    public WorldStorageContext context() { return context; }

    /** 붙인 API 백엔드(시험). */
    public ChunkStorage backend() { return backend; }

    byte[] read(ChunkStorage.Kind kind, int chunkX, int chunkZ) {
        Exception last = null;
        for (int attempt = 0; ; attempt++) {
            try {
                return backend.read(kind, chunkX, chunkZ);
            } catch (IOException | RuntimeException e) {
                last = e;
            }
            if (attempt >= readRetryBackoffMs.length) break;
            try {
                Thread.sleep(readRetryBackoffMs[attempt]);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        throw new StorageBackendException("storage backend " + key + " could not read " + kind + " " + chunkX + "," + chunkZ, last);
    }

    boolean contains(ChunkStorage.Kind kind, int chunkX, int chunkZ) throws IOException {
        try {
            return backend.contains(kind, chunkX, chunkZ);
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed: contains " + kind + " " + chunkX + "," + chunkZ, e);
        }
    }

    void write(ChunkStorage.Kind kind, int chunkX, int chunkZ, byte[] nbt) throws IOException {
        try {
            backend.write(kind, chunkX, chunkZ, nbt);
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed: write " + kind + " " + chunkX + "," + chunkZ, e);
        }
    }

    void delete(ChunkStorage.Kind kind, int chunkX, int chunkZ) throws IOException {
        try {
            backend.delete(kind, chunkX, chunkZ);
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed: delete " + kind + " " + chunkX + "," + chunkZ, e);
        }
    }

    void flush() throws IOException {
        try {
            backend.flush();
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed: flush", e);
        }
    }

    /** 백업 기준점(API beginBackup). 백엔드가 지원하지 않으면 null. */
    public org.domi.furnace.api.storage.StorageSnapshot beginBackup() throws IOException {
        try {
            return backend.beginBackup();
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed: beginBackup", e);
        }
    }

    /** 저장소 하나가 닫혔다. 마지막이면 백엔드를 닫는다. */
    void release() throws IOException {
        if (open.decrementAndGet() > 0 || !closed.compareAndSet(false, true)) return;
        try {
            backend.close();
        } catch (RuntimeException e) {
            throw new IOException("storage backend " + key + " failed: close", e);
        }
    }

    /** 백엔드를 닫았는가(시험). */
    public boolean isClosed() { return closed.get(); }
}
