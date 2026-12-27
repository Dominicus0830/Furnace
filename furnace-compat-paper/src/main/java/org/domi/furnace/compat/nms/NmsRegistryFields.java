package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.objects.AbstractObjectList;
import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceSet;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.AbstractMap;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.MappedRegistry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;

/**
 * 서버 레지스트리({@link NmsMappedRegistry})가 물려받은 바닐라 {@code MappedRegistry} 필드에 지금 내용을 보여 주는 보기를 넣는다. 실행 때 상위는
 * Paper 껍데기라 그대로 두면 이 필드들이 빈 채로 남아, 필드를 리플렉션으로 읽는 플러그인(Terra 의 {@code byKey})이 빈 레지스트리를 본다.
 * 보기는 읽기만 된다(고치면 {@link UnsupportedOperationException}) — 넣기는 {@code register} 로 한다.
 */
final class NmsRegistryFields {

    private NmsRegistryFields() {}

    /** 바닐라 이름의 필드. 축소 빌드의 손 틀에 없는 것은 빠진다. */
    private static final Map<String, Field> FIELDS = new LinkedHashMap<>();

    static {
        for (Field f : MappedRegistry.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            f.setAccessible(true);
            FIELDS.put(f.getName(), f);
        }
    }

    /** 껍데기의 동작 없는 필드라도 {@link NmsMappedRegistry} 가 따르는 것(리플렉션으로 읽고 써도 된다): 얼림 표지와 아래에서 거울로 채우는 목록. */
    static boolean honored(String name) {
        return switch (name) {
            case "frozen", "byLocation", "byValue", "byKey", "byId", "toId", "tags" -> true;
            default -> false;
        };
    }

    static <T> void install(NmsMappedRegistry<T> r) {
        set(r, "byLocation", new Live<>(r::holdersByLocation));
        set(r, "byValue", new Live<>(r::holdersByValue));
        set(r, "byKey", new ByKey<>(r));
        set(r, "byId", new ById<>(r));
        set(r, "toId", new ToId<>(r));
        set(r, "tags", new Tags<>(r));
    }

    private static void set(Object registry, String name, Object view) {
        Field f = FIELDS.get(name);
        if (f == null) return;
        try {
            f.set(registry, view);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 다른 지도의 지금 내용을 그대로 보여 준다(키 비교 방식도 그 지도의 것). */
    private static final class Live<K, V> extends AbstractMap<K, V> {
        private final Supplier<Map<K, V>> now;

        Live(Supplier<Map<K, V>> now) { this.now = now; }

        @Override
        public V get(Object k) { return now.get().get(k); }

        @Override
        public boolean containsKey(Object k) { return now.get().containsKey(k); }

        @Override
        public Set<Entry<K, V>> entrySet() { return Collections.unmodifiableMap(now.get()).entrySet(); }
    }

    private static final class ByKey<T> extends AbstractMap<ResourceKey<T>, Holder.Reference<T>> {
        private final NmsMappedRegistry<T> r;

        ByKey(NmsMappedRegistry<T> r) { this.r = r; }

        @Override
        public Holder.Reference<T> get(Object k) {
            return k instanceof ResourceKey<?> key && key.registry().equals(r.key().location()) ? r.holdersByLocation().get(key.location()) : null;
        }

        @Override
        public boolean containsKey(Object k) { return get(k) != null; }

        @Override
        public Set<Entry<ResourceKey<T>, Holder.Reference<T>>> entrySet() {
            Map<ResourceLocation, Holder.Reference<T>> all = r.holdersByLocation();
            return new java.util.AbstractSet<>() {
                @Override
                public Iterator<Entry<ResourceKey<T>, Holder.Reference<T>>> iterator() {
                    return all.values().stream().map(h -> Map.entry(h.key(), h)).iterator();
                }

                @Override
                public int size() { return all.size(); }
            };
        }
    }

    private static final class ById<T> extends AbstractObjectList<Holder.Reference<T>> {
        private final NmsMappedRegistry<T> r;

        ById(NmsMappedRegistry<T> r) { this.r = r; }

        @Override
        public Holder.Reference<T> get(int i) { return r.holdersById().get(i); }

        @Override
        public int size() { return r.holdersById().size(); }
    }

    /** 바닐라처럼 모르는 값은 -1. 1.20.1 의 필드 종류가 이 해시 지도 클래스라 그것을 이어받고, 읽는 길을 모두 서버 번호표로 돌린다. */
    private static final class ToId<T> extends Reference2IntOpenHashMap<T> {
        private static final long serialVersionUID = 1L;
        private final transient NmsMappedRegistry<T> r;

        ToId(NmsMappedRegistry<T> r) {
            this.r = r;
            defaultReturnValue(-1);
        }

        private Reference2IntOpenHashMap<T> now() {
            Reference2IntOpenHashMap<T> out = new Reference2IntOpenHashMap<>();
            r.idsByValue().forEach((v, id) -> out.put(v, id.intValue()));
            return out;
        }

        private static UnsupportedOperationException readOnly() { return new UnsupportedOperationException("registry ids"); }

        @Override
        public int getInt(Object value) {
            Integer id = r.idsByValue().get(value);
            return id == null ? defaultReturnValue() : id;
        }

        @Override
        public int getOrDefault(Object value, int other) {
            Integer id = r.idsByValue().get(value);
            return id == null ? other : id;
        }

        @Override
        public boolean containsKey(Object value) { return r.idsByValue().containsKey(value); }

        @Override
        public boolean containsValue(int id) { return r.idsByValue().containsValue(id); }

        @Override
        public int size() { return r.idsByValue().size(); }

        @Override
        public boolean isEmpty() { return r.idsByValue().isEmpty(); }

        @Override
        public Reference2IntMap.FastEntrySet<T> reference2IntEntrySet() { return now().reference2IntEntrySet(); }

        @Override
        public ReferenceSet<T> keySet() { return now().keySet(); }

        @Override
        public IntCollection values() { return now().values(); }

        @Override
        public Reference2IntOpenHashMap<T> clone() { return now(); }

        @Override
        public int put(T value, int id) { throw readOnly(); }

        @Override
        public int removeInt(Object value) { throw readOnly(); }

        @Override
        public void clear() { throw readOnly(); }
    }

    private static final class Tags<T> extends AbstractMap<TagKey<T>, HolderSet.Named<T>> {
        private final NmsMappedRegistry<T> r;

        Tags(NmsMappedRegistry<T> r) { this.r = r; }

        @SuppressWarnings("unchecked")
        @Override
        public HolderSet.Named<T> get(Object tag) { return tag instanceof TagKey<?> t ? r.getTag((TagKey<T>) t).orElse(null) : null; }

        @Override
        public boolean containsKey(Object tag) { return get(tag) != null; }

        @Override
        public Set<Entry<TagKey<T>, HolderSet.Named<T>>> entrySet() {
            Map<TagKey<T>, HolderSet.Named<T>> now = new LinkedHashMap<>();
            r.getTags().forEach(p -> now.put(p.getFirst(), p.getSecond()));
            return Collections.unmodifiableMap(now).entrySet();
        }
    }
}
