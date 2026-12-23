package org.domi.furnace.compat.nms;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.File;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.server.players.IpBanList;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.ServerOpList;
import net.minecraft.server.players.StoredUserEntry;
import net.minecraft.server.players.StoredUserList;
import net.minecraft.server.players.UserBanList;
import net.minecraft.server.players.UserWhiteList;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatInternals;

/**
 * 플레이어 목록의 관리자·차단·IP 차단·허용 목록 필드 리다이렉트(2026-12-17, {@code PlayerList.ops·bans·ipBans·whitelist}).
 *
 * <p>Paper 의 목록 객체({@code ServerOpList} 등, 전체 껍데기)를 생성자 없이 만들고 두 필드만 채운다: {@code file} 은 서버 목록 파일, {@code map} 은
 * 서버 목록을 그대로 비추는 {@link View}. 그래서 Paper 몸통({@code add·get·remove·contains·getUserList·getEntries·save·load}, {@code PlayerList#op} 등)이
 * 그대로 돌고, 넣고 빼는 것은 서버 목록에 들어가 로그인 검사·Bukkit API 가 같은 목록을 본다. 항목은 바닐라 JSON 으로 오간다(서버 쪽 {@code serialize} →
 * Paper {@code createEntry}, 거꾸로도) — 두 쪽 다 바닐라 저장 형식이라 값이 그대로다.
 *
 * <p>Paper {@code add} 는 지도에 넣은 뒤 파일을 쓰고, 서버 목록도 넣을 때 같은 파일을 쓴다(내용이 같다). Paper {@code load} 는 지도를 지운 뒤 파일의 항목을
 * 하나씩 넣는데, 지우기는 서버 목록이 파일을 다시 읽는 것으로 바꾸고 같은 항목 넣기는 아무것도 하지 않는다 — 파일을 읽는 도중에 지워 쓰지 않게.
 */
public final class NmsStoredLists {

    private NmsStoredLists() {}

    private record Built(Furnace server, StoredUserList<?, ?> list) {}

    private static final Map<String, Built> BUILT = new java.util.concurrent.ConcurrentHashMap<>();

    /** 바닐라 전용 서버에서는 늘 false(통합 서버의 "치트 허용"). 플러그인이 바꾸면 그 값. */
    private static volatile boolean allowCommandsForAllPlayers;

    public static ServerOpList ops(PlayerList self) { return (ServerOpList) list("ops", ServerOpList.class); }

    public static UserBanList bans(PlayerList self) { return (UserBanList) list("banned-players", UserBanList.class); }

    public static IpBanList ipBans(PlayerList self) { return (IpBanList) list("banned-ips", IpBanList.class); }

    public static UserWhiteList whitelist(PlayerList self) { return (UserWhiteList) list("whitelist", UserWhiteList.class); }

    public static boolean allowCommandsForAllPlayers(PlayerList self) { return allowCommandsForAllPlayers; }

    public static void allowCommandsForAllPlayers(PlayerList self, boolean value) { allowCommandsForAllPlayers = value; }

    /** 허용 목록을 지금 쓰는가(서버 값, 읽기 전용 — 켜고 끄기는 Bukkit setWhitelist·PlayerList#setUsingWhiteList 길). */
    public static boolean doWhiteList(PlayerList self) { return org.bukkit.craftbukkit.CraftServer.INSTANCE.hasWhitelist(); }

    /** Paper DedicatedPlayerList 의 순서. 깨진 파일은 Paper 의 읽기가 .backup 으로 옮겨 남긴다. 그 밖의 읽기 실패(입출력)는 경고만 하고 그 목록을 쓰지 않는다. */
    public static void loadAndSave(PlayerList self) {
        boolean bansRead = load(bans(self));
        if (bansRead) save(bans(self));
        if (load(ipBans(self))) save(ipBans(self));
        boolean opsRead = load(ops(self));
        boolean whitelistRead = load(whitelist(self));
        if (opsRead) save(ops(self));
        if (whitelistRead && !whitelist(self).getFile().exists()) save(whitelist(self));
    }

    private static boolean load(StoredUserList<?, ?> list) {
        try {
            list.load();
            return true;
        } catch (Exception e) {
            LOG.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.stored-list-load-failed", list.getFile().getName()), e);
            return false;
        }
    }

    private static void save(StoredUserList<?, ?> list) {
        try {
            list.save();
        } catch (Exception e) {
            LOG.warn(org.domi.furnace.compat.i18n.CompatLang.t("compat.stored-list-save-failed", list.getFile().getName()), e);
        }
    }

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(NmsStoredLists.class);

    private static StoredUserList<?, ?> list(String name, Class<?> type) {
        Furnace server = Furnace.server();
        Built b = BUILT.get(name);
        if (b != null && b.server() == server) return b.list();
        synchronized (NmsStoredLists.class) {
            b = BUILT.get(name);
            if (b != null && b.server() == server) return b.list();
            StoredUserList<?, ?> list = (StoredUserList<?, ?>) NmsBoundBehaviors.allocate(type);
            File file = CompatInternals.get().serverDirectory().resolve(name + ".json").toFile();
            set(list, "file", file);
            set(list, "map", new View(name, list));
            BUILT.put(name, new Built(server, list));
            return list;
        }
    }

    private static void set(StoredUserList<?, ?> target, String name, Object value) {
        try {
            Field f = StoredUserList.class.getDeclaredField(name);
            f.setAccessible(true);
            f.set(target, value);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("StoredUserList." + name, e);
        }
    }

    private static final MethodHandle CREATE, SERIALIZE;

    static {
        MethodHandle create = null, serialize = null;
        try {
            var lookup = MethodHandles.privateLookupIn(StoredUserList.class, MethodHandles.lookup());
            create = lookup.findVirtual(StoredUserList.class, "createEntry", MethodType.methodType(StoredUserEntry.class, JsonObject.class));
            serialize = MethodHandles.privateLookupIn(StoredUserEntry.class, MethodHandles.lookup())
                    .findVirtual(StoredUserEntry.class, "serialize", MethodType.methodType(void.class, JsonObject.class));
        } catch (ReflectiveOperationException | LinkageError e) {
            // 껍데기 없는 실행(틀만 있는 일반 시험) — 목록을 쓸 때 던진다
        }
        CREATE = create;
        SERIALIZE = serialize;
    }

    /** 서버 목록 하나를 비추는 지도(키 = 바닐라 getKeyForUser, 값 = Paper 항목). */
    static final class View extends AbstractMap<String, Object> {
        private final String name;
        private final StoredUserList<?, ?> owner;

        View(String name, StoredUserList<?, ?> owner) {
            this.name = name;
            this.owner = owner;
        }

        private Object paper(String json) {
            try {
                return CREATE.invoke(owner, JsonParser.parseString(json).getAsJsonObject());
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        private static String json(Object entry) {
            try {
                JsonObject o = new JsonObject();
                SERIALIZE.invoke((StoredUserEntry<?>) entry, o);
                return o.toString();
            } catch (Throwable t) {
                throw rethrow(t);
            }
        }

        @Override
        public Object get(Object key) {
            if (!(key instanceof String k)) return null;
            String json = CompatInternals.get().storedUserEntry(name, k);
            return json == null ? null : paper(json);
        }

        @Override
        public boolean containsKey(Object key) { return key instanceof String k && CompatInternals.get().storedUserEntry(name, k) != null; }

        @Override
        public Object put(String key, Object value) {
            Object old = get(key);
            CompatInternals.get().putStoredUserEntry(name, key, json(value));
            return old;
        }

        @Override
        public Object remove(Object key) {
            if (!(key instanceof String k)) return null;
            Object old = get(k);
            if (old != null) CompatInternals.get().removeStoredUserEntry(name, k);
            return old;
        }

        /** Paper load 의 첫걸음 — 서버 목록이 같은 파일을 다시 읽는다(실패는 뒤이은 Paper 의 파일 읽기가 같은 오류로 던진다). */
        @Override
        public void clear() {
            try {
                CompatInternals.get().reloadStoredUserList(name);
            } catch (java.io.IOException | RuntimeException e) {
                // Paper load 가 이어서 같은 파일을 읽다 같은 까닭으로 던진다
            }
        }

        @Override
        public Set<Entry<String, Object>> entrySet() {
            return new AbstractSet<>() {
                @Override
                public Iterator<Entry<String, Object>> iterator() {
                    Map<String, String> snap = new LinkedHashMap<>(CompatInternals.get().storedUserEntries(name));
                    Iterator<Map.Entry<String, String>> it = snap.entrySet().iterator();
                    return new Iterator<>() {
                        String last;

                        @Override
                        public boolean hasNext() { return it.hasNext(); }

                        @Override
                        public Entry<String, Object> next() {
                            var e = it.next();
                            last = e.getKey();
                            return new SimpleImmutableEntry<>(e.getKey(), paper(e.getValue()));
                        }

                        @Override
                        public void remove() {
                            if (last == null) throw new IllegalStateException();
                            CompatInternals.get().removeStoredUserEntry(name, last);
                            last = null;
                        }
                    };
                }

                @Override
                public int size() { return CompatInternals.get().storedUserEntries(name).size(); }
            };
        }

        @Override
        public int size() { return CompatInternals.get().storedUserEntries(name).size(); }
    }

    private static RuntimeException rethrow(Throwable t) {
        if (t instanceof RuntimeException r) return r;
        if (t instanceof Error e) throw e;
        return new IllegalStateException(t);
    }
}
