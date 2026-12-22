package org.domi.furnace.compat.nms;

import it.unimi.dsi.fastutil.ints.IntCollection;
import it.unimi.dsi.fastutil.ints.IntCollections;
import it.unimi.dsi.fastutil.objects.AbstractObject2IntMap;
import it.unimi.dsi.fastutil.objects.AbstractObjectSet;
import it.unimi.dsi.fastutil.objects.Object2IntFunction;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.ObjectSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code recipesUsed =>} 줄, 2026-12-22): 화로가 쓴 레시피 → 횟수(바닐라 final Object2IntOpenHashMap). 필드 형식이
 * 구체 클래스라 하위 클래스로 살아 있는 보기를 만든다 — 물려받은 표는 비워 두고 공개 메서드를 모두 덮어쓴다. 읽기는 부를 때마다 서버 표의 사본에 묻고, 바꾸기는 사본에
 * 진짜 연산을 한 뒤 달라진 레시피만 서버에 적는다. 반복자의 remove 와 항목의 setValue 도 서버에 닿는다. 월드 밖은 저장 꼴 {@code RecipesUsed}.
 */
public final class NmsRecipesUsed extends Object2IntOpenHashMap<ResourceLocation> {

    private static final String KEY = "AbstractFurnaceBlockEntity#recipesUsed", TAG = "RecipesUsed";

    private final transient BlockEntity be;

    private NmsRecipesUsed(BlockEntity be) {
        super(0);
        this.be = be;
    }

    /** 화로마다 늘 같은 표. */
    public static Object2IntOpenHashMap<?> of(BlockEntity be) {
        return (NmsRecipesUsed) be.furnaceOwn(KEY, () -> new NmsRecipesUsed(be));
    }

    @SuppressWarnings("unchecked")
    private Object2IntOpenHashMap<ResourceLocation> now() {
        Object2IntOpenHashMap<ResourceLocation> m = new Object2IntOpenHashMap<>();
        if (be == null) return m;   // 상위 생성자
        m.defaultReturnValue(defRetValue);
        if (NmsBlockEntityState.inWorld(be)) {
            ((Map<String, Integer>) NmsBlockEntityFields.named(be, KEY)).forEach((k, v) -> m.put(ResourceLocation.parse(k), (int) v));
        } else {
            NbtCompound used = be.furnaceDetachedSave().getCompound(TAG);
            for (String k : used.keys()) m.put(ResourceLocation.parse(k), used.getInt(k));
        }
        return m;
    }

    /** 지금 표의 사본에 op 를 하고 달라진 것만 서버에 적는다. */
    private <T> T change(java.util.function.Function<Object2IntOpenHashMap<ResourceLocation>, T> op) {
        Object2IntOpenHashMap<ResourceLocation> before = now(), after = before.clone();
        T result = op.apply(after);
        Map<String, Integer> patch = new HashMap<>();
        for (var e : before.object2IntEntrySet()) if (!after.containsKey(e.getKey())) patch.put(e.getKey().toString(), null);
        for (var e : after.object2IntEntrySet()) {
            if (!before.containsKey(e.getKey()) || before.getInt(e.getKey()) != e.getIntValue()) patch.put(e.getKey().toString(), e.getIntValue());
        }
        if (patch.isEmpty()) return result;
        NmsBlockEntityState.write(be, KEY, patch, n -> {
            NbtCompound used = n.getCompound(TAG);
            patch.forEach((k, v) -> {
                if (v == null) used.remove(k);
                else used.putInt(k, v);
            });
            n.putCompound(TAG, used);
        });
        return result;
    }

    // ------------------------------------------------------------------ 읽기

    @Override public int size() { return now().size(); }

    @Override public boolean isEmpty() { return now().isEmpty(); }

    @Override public int getInt(Object k) { return now().getInt(k); }

    @Override public boolean containsKey(Object k) { return now().containsKey(k); }

    @Override public boolean containsValue(int v) { return now().containsValue(v); }

    @Override public int getOrDefault(Object k, int dflt) { return now().getOrDefault(k, dflt); }

    @Override public int hashCode() { return now().hashCode(); }

    @Override public boolean equals(Object o) { return o == this || now().equals(o); }

    @Override public String toString() { return now().toString(); }

    /** 바닐라 clone 처럼 따로 노는 사본. */
    @Override public Object2IntOpenHashMap<ResourceLocation> clone() { return now(); }

    @Override public void ensureCapacity(int capacity) {}

    @Override public boolean trim() { return true; }

    @Override public boolean trim(int n) { return true; }

    // ------------------------------------------------------------------ 바꾸기

    @Override public int put(ResourceLocation k, int v) { return change(m -> m.put(k, v)); }

    @Override
    public void putAll(Map<? extends ResourceLocation, ? extends Integer> other) {
        change(m -> {
            m.putAll(other);
            return null;
        });
    }

    @Override public int addTo(ResourceLocation k, int incr) { return change(m -> m.addTo(k, incr)); }

    @Override public int removeInt(Object k) { return change(m -> m.removeInt(k)); }

    @Override public int putIfAbsent(ResourceLocation k, int v) { return change(m -> m.putIfAbsent(k, v)); }

    @Override public boolean remove(Object k, int v) { return change(m -> m.remove(k, v)); }

    @Override public boolean replace(ResourceLocation k, int old, int v) { return change(m -> m.replace(k, old, v)); }

    @Override public int replace(ResourceLocation k, int v) { return change(m -> m.replace(k, v)); }

    @Override public int computeIfAbsent(ResourceLocation k, ToIntFunction<? super ResourceLocation> f) { return change(m -> m.computeIfAbsent(k, f)); }

    @Override
    public int computeIfAbsent(ResourceLocation k, Object2IntFunction<? super ResourceLocation> f) { return change(m -> m.computeIfAbsent(k, f)); }

    @Override
    public int computeIntIfPresent(ResourceLocation k, BiFunction<? super ResourceLocation, ? super Integer, ? extends Integer> f) {
        return change(m -> m.computeIntIfPresent(k, f));
    }

    @Override
    public int computeInt(ResourceLocation k, BiFunction<? super ResourceLocation, ? super Integer, ? extends Integer> f) { return change(m -> m.computeInt(k, f)); }

    @Override
    public int merge(ResourceLocation k, int v, BiFunction<? super Integer, ? super Integer, ? extends Integer> f) { return change(m -> m.merge(k, v, f)); }

    @Override
    public void clear() {
        change(m -> {
            m.clear();
            return null;
        });
    }

    // ------------------------------------------------------------------ 묶음 보기(반복은 부른 때의 사본을 돌고 remove·setValue 는 서버로)

    private final class Entry extends AbstractObject2IntMap.BasicEntry<ResourceLocation> {
        Entry(ResourceLocation k, int v) { super(k, v); }

        @Override
        public int setValue(int v) {
            int old = value;
            NmsRecipesUsed.this.put(key, v);
            value = v;
            return old;
        }
    }

    private final class Entries implements ObjectIterator<Object2IntMap.Entry<ResourceLocation>> {
        private final ObjectIterator<Object2IntMap.Entry<ResourceLocation>> from = now().object2IntEntrySet().iterator();
        private Entry last;

        @Override public boolean hasNext() { return from.hasNext(); }

        @Override
        public Object2IntMap.Entry<ResourceLocation> next() {
            var e = from.next();
            return last = new Entry(e.getKey(), e.getIntValue());
        }

        @Override
        public void remove() {
            if (last == null) throw new IllegalStateException();
            NmsRecipesUsed.this.removeInt(last.getKey());
            last = null;
        }
    }

    private final class EntrySet extends AbstractObjectSet<Object2IntMap.Entry<ResourceLocation>> implements Object2IntMap.FastEntrySet<ResourceLocation> {
        @Override public ObjectIterator<Object2IntMap.Entry<ResourceLocation>> iterator() { return new Entries(); }

        @Override public ObjectIterator<Object2IntMap.Entry<ResourceLocation>> fastIterator() { return new Entries(); }

        @Override public int size() { return NmsRecipesUsed.this.size(); }

        @Override public boolean contains(Object o) { return now().object2IntEntrySet().contains(o); }

        @Override
        public boolean remove(Object o) { return o instanceof Map.Entry<?, ?> e && e.getValue() instanceof Integer v && NmsRecipesUsed.this.remove(e.getKey(), (int) v); }

        @Override public void clear() { NmsRecipesUsed.this.clear(); }
    }

    private final class Keys extends AbstractObjectSet<ResourceLocation> {
        @Override
        public ObjectIterator<ResourceLocation> iterator() {
            Entries it = new Entries();
            return new ObjectIterator<>() {
                @Override public boolean hasNext() { return it.hasNext(); }

                @Override public ResourceLocation next() { return it.next().getKey(); }

                @Override public void remove() { it.remove(); }
            };
        }

        @Override public int size() { return NmsRecipesUsed.this.size(); }

        @Override public boolean contains(Object o) { return containsKey(o); }

        @Override
        public boolean remove(Object o) {
            return change(m -> {
                int n = m.size();
                m.removeInt(o);
                return m.size() != n;
            });
        }

        @Override public void clear() { NmsRecipesUsed.this.clear(); }
    }

    @Override public Object2IntMap.FastEntrySet<ResourceLocation> object2IntEntrySet() { return new EntrySet(); }

    @Override public ObjectSet<ResourceLocation> keySet() { return new Keys(); }

    /** 횟수 모음(사본, 읽기 전용 — 값만으로 지우는 것은 잇지 않는다). */
    @Override public IntCollection values() { return IntCollections.unmodifiable(now().values()); }
}
