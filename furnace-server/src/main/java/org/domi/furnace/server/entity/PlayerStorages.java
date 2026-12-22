// 플러그인 플레이어 저장 백엔드(점검 묶음 마 2부)를 붙인 주 월드 폴더. PlayerData·PlayerStats·PlayerAdvancements 는 그 폴더가 붙어 있으면
// 파일 대신 이것을 부른다. 붙어 있지 않으면(기본) 바닐라 파일 길 그대로다. 폴더로 가려 쥐므로 다른 폴더를 쓰는 시험 서버에는 걸리지 않는다.
package org.domi.furnace.server.entity;

import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import org.domi.furnace.api.storage.PlayerStorage;
import org.domi.furnace.server.i18n.Lang;

public final class PlayerStorages {

    private PlayerStorages() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(PlayerStorages.class);

    /** 읽기를 다시 해 보기 전 기다림(ms). 시험이 줄인다. */
    static long[] readRetryBackoffMs = {50, 250, 1000};

    /** 붙은 백엔드 하나. */
    public static final class Bound {
        private final Path dir;
        private final String key;
        private final PlayerStorage storage;

        private Bound(Path dir, String key, PlayerStorage storage) {
            this.dir = dir;
            this.key = key;
            this.storage = storage;
        }

        public String key() { return key; }

        public PlayerStorage storage() { return storage; }

        /** 읽기 — 몇 번 다시 해 보고 안 되면 StorageBackendException(빈 데이터로 시작해 덮지 않게 부르는 쪽이 멈춘다). */
        public byte[] read(PlayerStorage.Kind kind, UUID id) {
            Exception last = null;
            for (int attempt = 0; ; attempt++) {
                try {
                    return storage.read(kind, id);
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
            throw new org.domi.furnace.server.world.anvil.StorageBackendException(
                    "player storage " + key + " could not read " + kind + " " + id, last);
        }

        public void write(PlayerStorage.Kind kind, UUID id, byte[] data) throws IOException {
            try {
                storage.write(kind, id, data);
            } catch (RuntimeException e) {
                throw new IOException("player storage " + key + " failed: write " + kind + " " + id, e);
            }
        }

        public boolean contains(PlayerStorage.Kind kind, UUID id) throws IOException {
            try {
                return storage.contains(kind, id);
            } catch (RuntimeException e) {
                throw new IOException("player storage " + key + " failed: contains " + kind + " " + id, e);
            }
        }

        public java.util.List<UUID> list(PlayerStorage.Kind kind) throws IOException {
            try {
                return new java.util.ArrayList<>(storage.list(kind));
            } catch (RuntimeException e) {
                throw new IOException("player storage " + key + " failed: list " + kind, e);
            }
        }

        /** 백업 기준점. 백엔드가 지원하지 않으면 null. */
        public org.domi.furnace.api.storage.StorageSnapshot beginBackup() throws IOException {
            try {
                return storage.beginBackup();
            } catch (RuntimeException e) {
                throw new IOException("player storage " + key + " failed: beginBackup", e);
            }
        }

        public long lastModified(PlayerStorage.Kind kind, UUID id) throws IOException {
            try {
                return storage.lastModified(kind, id);
            } catch (RuntimeException e) {
                throw new IOException("player storage " + key + " failed: lastModified " + kind + " " + id, e);
            }
        }
    }

    private static volatile Bound bound;

    private static Path norm(Path p) { return p.toAbsolutePath().normalize(); }

    /** 주 월드 폴더 worldDir 에 백엔드를 붙인다(서버 시작 때 첫 접속 전에 한 번). 이미 붙어 있으면 예외. */
    public static synchronized Bound bind(Path worldDir, String key, PlayerStorage storage) {
        if (bound != null) throw new IllegalStateException("a player storage backend is already bound: " + bound.key);
        Bound b = new Bound(norm(worldDir), key, java.util.Objects.requireNonNull(storage, "storage"));
        bound = b;
        LOG.info(Lang.t("storage.players-opened", key));
        return b;
    }

    /** 떼고 닫는다(서버 종료 마지막·시험). 붙은 게 없으면 아무것도 안 한다. */
    public static synchronized void closeAndUnbind() throws IOException {
        Bound b = bound;
        bound = null;
        if (b == null) return;
        try {
            b.storage.close();
        } catch (RuntimeException e) {
            throw new IOException("player storage " + b.key + " failed: close", e);
        }
    }

    /** 그 폴더에 붙은 백엔드(없으면 null — 바닐라 파일). */
    public static Bound of(Path worldDir) {
        Bound b = bound;
        if (b == null || worldDir == null) return null;
        return b.dir.equals(norm(worldDir)) ? b : null;
    }
}
