// 저장 백엔드 공급자 저장소(LifecycleEvents.STORAGE). 키 → (플러그인, 공급자). 월드는 만들 때 한 번 키로 찾아 백엔드를 열고,
// 연 백엔드를 월드가 사는 동안 쥔다(플러그인이 꺼져도 끊지 않는다 — 끊으면 저장할 곳이 없어 데이터를 잃는다).
package org.domi.furnace.server.plugin;

import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.domi.furnace.api.plugin.lifecycle.StorageRegistrar;
import org.domi.furnace.api.storage.PlayerStorageProvider;
import org.domi.furnace.api.storage.WorldStorageProvider;

public final class StorageStore {

    private static final Pattern KEY = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    private record Entry(String owner, WorldStorageProvider provider) {}

    private record PlayerEntry(String owner, PlayerStorageProvider provider) {}

    private final Map<String, Entry> worlds = new ConcurrentHashMap<>();
    private final Map<String, PlayerEntry> players = new ConcurrentHashMap<>();

    /** 그 키의 플레이어 저장 공급자(없거나 플러그인이 꺼졌으면 null). */
    public PlayerStorageProvider players(String key) {
        PlayerEntry e = key == null ? null : players.get(key);
        return e == null ? null : e.provider();
    }

    /** 그 키의 월드 저장 공급자(없거나 플러그인이 꺼졌으면 null). 아무 스레드. */
    public WorldStorageProvider world(String key) {
        Entry e = key == null ? null : worlds.get(key);
        return e == null ? null : e.provider();
    }

    /** 그 키를 등록한 플러그인 이름(없으면 null). */
    public String ownerOf(String key) {
        Entry e = key == null ? null : worlds.get(key);
        return e == null ? null : e.owner();
    }

    /** 등록된 월드 저장 키(정렬). */
    public java.util.Set<String> worldKeys() { return new TreeSet<>(worlds.keySet()); }

    /** 플러그인이 꺼졌다 — 그 플러그인 키를 뺀다(새로 여는 월드는 그 키를 못 찾는다. 이미 연 백엔드는 월드가 쥔다). */
    public void removeOwner(String owner) {
        worlds.values().removeIf(e -> e.owner().equals(owner));
        players.values().removeIf(e -> e.owner().equals(owner));
    }

    /** 그 플러그인에 묶인 등록기. close() 뒤에는 쓸 수 없다. */
    public Registrar registrar(String owner, String namespace, Logger logger) { return new Registrar(owner, namespace, logger); }

    public final class Registrar implements StorageRegistrar {
        private final String owner;
        private final String namespace;
        private final Logger logger;
        private volatile boolean open = true;

        Registrar(String owner, String namespace, Logger logger) {
            this.owner = owner;
            this.namespace = namespace;
            this.logger = logger;
        }

        public void close() { open = false; }

        private String fullKey(String key, Object provider) {
            if (!open) throw new IllegalStateException("storage backends can only be registered inside a STORAGE handler");
            java.util.Objects.requireNonNull(key, "key");
            java.util.Objects.requireNonNull(provider, "provider");
            String full = key.indexOf(':') < 0 ? namespace + ":" + key : key;
            if (!KEY.matcher(full).matches()) throw new IllegalArgumentException("invalid key format (namespace:path): " + key);
            if (!full.startsWith(namespace + ":")) {
                throw new IllegalArgumentException("the key namespace must be this plugin's '" + namespace + "': " + key);
            }
            return full;
        }

        @Override
        public String playerStorage(String key, PlayerStorageProvider provider) {
            String full = fullKey(key, provider);
            PlayerEntry prev = players.get(full);
            if (prev != null && !prev.owner().equals(owner)) {
                throw new IllegalArgumentException("storage key already used by another plugin (" + prev.owner() + "): " + full);
            }
            players.put(full, new PlayerEntry(owner, provider));
            if (logger != null) logger.fine("player storage registered: " + full);
            return full;
        }

        @Override
        public String worldStorage(String key, WorldStorageProvider provider) {
            String full = fullKey(key, provider);
            Entry prev = worlds.get(full);
            if (prev != null && !prev.owner().equals(owner)) {
                throw new IllegalArgumentException("storage key already used by another plugin (" + prev.owner() + "): " + full);
            }
            worlds.put(full, new Entry(owner, provider));
            if (logger != null) logger.fine("world storage registered: " + full);
            return full;
        }
    }
}
