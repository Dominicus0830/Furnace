package org.domi.furnace.compat.nms;

import java.util.AbstractMap;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;
import java.util.function.IntSupplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import org.domi.furnace.api.internal.ChunkInternals;

/**
 * 바닐라 MapItemSavedData 의 공개 필드 {@code decorations}(이름 → 표식) 자리에 두는 <b>살아 있는 보기</b>. 서버 지도에 붙은 뒤에는 읽기·쓰기가 모두 서버 지도의
 * 표식 맵에 바로 닿는다 — put·remove·clear 는 바닐라의 맵 직접 쓰기처럼 개수 세기·저장 표시·보내기 표시를 하지 않는다(플러그인이 이어서 setDecorationsDirty 를 부른다).
 * 아직 서버에 없는 지도(번호 -1)는 이 객체 안 맵에 들고 있다가 그 지도를 서버에 둘 때 함께 옮긴다.
 * 순서는 바닐라 맵(HashMap)이 아니라 서버 지도의 넣은 순서다 — 바닐라도 표식 순서를 약속하지 않는다(보내는 패킷 순서만 다를 수 있다).
 */
public final class NmsMapDecorationsView extends AbstractMap<String, MapDecoration> {

    private final IntSupplier id;
    /** 서버에 붙기 전 표식. 붙은 뒤에는 쓰지 않는다. */
    private final Map<String, MapDecoration> detached = new LinkedHashMap<>();

    public NmsMapDecorationsView(IntSupplier id) { this.id = id; }

    private static ChunkInternals bridge() { return NmsChunks.bridge(); }

    /** 서버 표식 → Mojang 이름 표식. */
    public static MapDecoration toNms(ChunkInternals.MapCursorInfo c) {
        String type = c.type().substring(c.type().indexOf(':') + 1);
        return new MapDecoration(MapDecoration.Type.valueOf(type.toUpperCase(java.util.Locale.ROOT)), c.x(), c.y(), c.direction(), c.caption() == null ? null : Component.fromFurnace(c.caption()));
    }

    /** Mojang 이름 표식 → 서버 표식. */
    public static ChunkInternals.MapCursorInfo toInfo(MapDecoration d) {
        return new ChunkInternals.MapCursorInfo(typeName(d.getType()), d.getX(), d.getY(), d.getRot(), d.getName() == null ? null : Component.furnace(d.getName()));
    }

    /** 표식 종류의 서버 이름(minecraft:player). */
    public static String typeName(MapDecoration.Type type) { return "minecraft:" + type.name().toLowerCase(java.util.Locale.ROOT); }

    /** 서버에 붙기 전 들고 있던 표식(붙일 때 옮긴다). */
    public Map<String, MapDecoration> detachedEntries() { return detached; }

    private Map<String, ChunkInternals.MapCursorInfo> server(int i) { return bridge().mapDecorations(i); }

    @Override
    public int size() {
        int i = id.getAsInt();
        return i < 0 ? detached.size() : server(i).size();
    }

    @Override
    public boolean containsKey(Object key) {
        int i = id.getAsInt();
        return i < 0 ? detached.containsKey(key) : server(i).containsKey(key);
    }

    @Override
    public MapDecoration get(Object key) {
        int i = id.getAsInt();
        if (i < 0) return detached.get(key);
        var c = server(i).get(key);
        return c == null ? null : toNms(c);
    }

    @Override
    public MapDecoration put(String key, MapDecoration value) {
        java.util.Objects.requireNonNull(value, "value");
        int i = id.getAsInt();
        if (i < 0) return detached.put(key, value);
        var old = (ChunkInternals.MapCursorInfo) bridge().mapEdit(i, new ChunkInternals.MapEdit.PutRaw(key, toInfo(value)));
        return old == null ? null : toNms(old);
    }

    @Override
    public MapDecoration remove(Object key) {
        int i = id.getAsInt();
        if (i < 0) return detached.remove(key);
        if (!(key instanceof String k)) return null;
        var old = (ChunkInternals.MapCursorInfo) bridge().mapEdit(i, new ChunkInternals.MapEdit.RemoveRaw(k));
        return old == null ? null : toNms(old);
    }

    @Override
    public void clear() {
        int i = id.getAsInt();
        if (i < 0) detached.clear();
        else bridge().mapEdit(i, new ChunkInternals.MapEdit.ClearRaw());
    }

    @Override
    public Set<Entry<String, MapDecoration>> entrySet() {
        return new AbstractSet<>() {
            @Override
            public int size() { return NmsMapDecorationsView.this.size(); }

            @Override
            public Iterator<Entry<String, MapDecoration>> iterator() {
                int i = id.getAsInt();
                if (i < 0) return detached.entrySet().iterator();
                // 읽는 순간의 사본을 돈다(서버 지도는 다른 스레드에서도 바뀐다). 반복자 remove·setValue 는 서버에 쓴다.
                List<String> keys = new ArrayList<>();
                List<MapDecoration> values = new ArrayList<>();
                for (var e : server(i).entrySet()) {
                    keys.add(e.getKey());
                    values.add(toNms(e.getValue()));
                }
                return new Iterator<>() {
                    private int next;
                    private int last = -1;

                    @Override
                    public boolean hasNext() { return next < keys.size(); }

                    @Override
                    public Entry<String, MapDecoration> next() {
                        if (!hasNext()) throw new NoSuchElementException();
                        last = next++;
                        String k = keys.get(last);
                        return new SimpleEntry<>(k, values.get(last)) {
                            @Override
                            public MapDecoration setValue(MapDecoration v) {
                                super.setValue(v);
                                return NmsMapDecorationsView.this.put(k, v);
                            }
                        };
                    }

                    @Override
                    public void remove() {
                        if (last < 0) throw new IllegalStateException();
                        NmsMapDecorationsView.this.remove(keys.get(last));
                        last = -1;
                    }
                };
            }
        };
    }
}
