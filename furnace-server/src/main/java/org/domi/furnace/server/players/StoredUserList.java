// 바닐라 StoredUserList 이식 — 키(UUID 문자열·IP)→항목 HashMap 을 그대로 써서 저장 순서까지 바닐라와 같다.
// Gson pretty-print 배열로 저장하고, 값이 바뀔 때마다 즉시 파일에 쓴다. 여러 스레드(네트워크·명령)에서 쓰이므로 동기화한다.
package org.domi.furnace.server.players;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.players.StoredUserList")
public abstract class StoredUserList<K, V extends StoredUserEntry<K>> {

    private static final Logger log = LoggerFactory.getLogger(StoredUserList.class);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path file;
    private final Map<String, V> map = new HashMap<>();

    protected StoredUserList(Path file) {
        this.file = file;
    }

    public Path getFile() { return file; }

    public synchronized void add(V entry) {
        V old = map.put(getKeyForUser(entry.getUser()), entry);
        try {
            save();
        } catch (IOException e) {
            log.warn("Could not save the list after adding a user.", e);
        }
        if (entry.getUser() != null && (old == null || !unchanged(old, entry))) changes.accept(entry, true);
    }

    /** 바뀜을 지켜보는 쪽(항목, 넣었는가) — 관리 접속의 알림. */
    private volatile java.util.function.BiConsumer<V, Boolean> changes = (entry, added) -> {};

    void changes(java.util.function.BiConsumer<V, Boolean> listener) { this.changes = listener; }

    /** 바닐라 add 의 equals 판정 — 같은 항목을 다시 넣은 것이면 알리지 않는다. */
    protected boolean unchanged(V old, V now) { return false; }

    /** 바닐라 StoredUserList.clear. */
    public synchronized void clear() {
        for (V v : map.values()) if (v.getUser() != null) changes.accept(v, false);
        map.clear();
        try {
            save();
        } catch (IOException e) {
            log.warn("Could not save the list after removing a user.", e);
        }
    }

    public synchronized V get(K user) {
        removeExpired();
        return map.get(getKeyForUser(user));
    }

    public synchronized void remove(K user) {
        V old = map.remove(getKeyForUser(user));
        try {
            save();
        } catch (IOException e) {
            log.warn("Could not save the list after removing a user.", e);
        }
        if (old != null) changes.accept(old, false);
    }

    public void remove(StoredUserEntry<K> entry) { remove(entry.getUser()); }

    public synchronized String[] getUserList() { return map.keySet().toArray(new String[0]); }

    public synchronized boolean isEmpty() { return map.isEmpty(); }

    protected String getKeyForUser(K user) { return user.toString(); }

    protected synchronized boolean contains(K user) { return map.containsKey(getKeyForUser(user)); }

    private void removeExpired() {
        List<K> expired = new ArrayList<>();
        for (V v : map.values()) if (v.hasExpired()) expired.add(v.getUser());
        for (K k : expired) map.remove(getKeyForUser(k));
    }

    protected abstract StoredUserEntry<K> createEntry(JsonObject json);

    /** 항목 사본(순서 = HashMap 순회). */
    public synchronized Collection<V> getEntries() { return List.copyOf(map.values()); }

    public synchronized void save() throws IOException {
        JsonArray arr = new JsonArray();
        for (V v : map.values()) {
            JsonObject o = new JsonObject();
            v.serialize(o);
            arr.add(o);
        }
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            GSON.toJson(arr, GSON.newJsonWriter(w));
        }
    }

    @SuppressWarnings("unchecked")
    public synchronized void load() throws IOException {
        if (!Files.exists(file)) return;
        try (BufferedReader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            map.clear();
            JsonArray arr = GSON.fromJson(r, JsonArray.class);
            if (arr == null) return;
            for (JsonElement el : arr) {
                if (!el.isJsonObject()) {
                    throw new JsonSyntaxException("Expected entry to be a JsonObject, was " + typeName(el));
                }
                StoredUserEntry<K> e = createEntry(el.getAsJsonObject());
                if (e.getUser() != null) map.put(getKeyForUser(e.getUser()), (V) e);
            }
        }
    }

    // ------------------------------------------------------------------ 호환 다리(NMS StoredUserList 보기)

    /** 키 → 항목 JSON(바닐라 serialize) 사본, 지도 순서. 만료 항목은 지우지 않는다(바닐라 지도 그대로). */
    public synchronized java.util.LinkedHashMap<String, String> entriesJson() {
        java.util.LinkedHashMap<String, String> out = new java.util.LinkedHashMap<>();
        map.forEach((k, v) -> out.put(k, json(v)));
        return out;
    }

    /** 키의 항목 JSON, 없으면 null(만료를 지우지 않는다 — 바닐라 map.get). */
    public synchronized String entryJson(String key) {
        V v = map.get(key);
        return v == null ? null : json(v);
    }

    /**
     * 바닐라 map.put 다음 save 와 같다(StoredUserList#add). 같은 키에 같은 JSON 이 이미 있으면 아무것도 하지 않는다 — NMS 목록을 파일에서 다시
     * 읽을 때(바닐라 load 는 지운 뒤 항목마다 넣는다) 이 목록이 먼저 같은 파일을 읽어 두므로, 항목마다 파일을 다시 쓰지 않게.
     */
    @SuppressWarnings("unchecked")
    public synchronized void putJson(String key, String json) {
        V old = map.get(key);
        if (old != null && json(old).equals(json)) return;
        V now = (V) createEntry(com.google.gson.JsonParser.parseString(json).getAsJsonObject());
        map.put(key, now);
        try {
            save();
        } catch (IOException e) {
            log.warn("Could not save the list after adding a user.", e);
        }
        if (now.getUser() != null) changes.accept(now, true);
    }

    /** 바닐라 map.remove 다음 save(StoredUserList#remove). */
    public synchronized void removeKey(String key) {
        V old = map.remove(key);
        try {
            save();
        } catch (IOException e) {
            log.warn("Could not save the list after removing a user.", e);
        }
        if (old != null) changes.accept(old, false);
    }

    private static String json(StoredUserEntry<?> v) {
        JsonObject o = new JsonObject();
        v.serialize(o);
        return o.toString();
    }

    /** GsonHelper.getType. */
    static String typeName(JsonElement el) {
        String s = String.valueOf(el);
        if (s.length() > 10) s = s.substring(0, 10) + "...";
        if (el == null) return "null (missing)";
        if (el.isJsonNull()) return "null (json)";
        if (el.isJsonArray()) return "an array (" + s + ")";
        if (el.isJsonObject()) return "an object (" + s + ")";
        if (el.isJsonPrimitive()) {
            var p = el.getAsJsonPrimitive();
            if (p.isNumber()) return "a number (" + s + ")";
            if (p.isBoolean()) return "a boolean (" + s + ")";
        }
        return s;
    }
}
