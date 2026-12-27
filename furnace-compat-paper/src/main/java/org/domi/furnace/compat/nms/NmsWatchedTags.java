package org.domi.furnace.compat.nms;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;

/**
 * 쓰기 통과 태그(2026-12-20, 설계 docs/compat/base-spawner-bridge-2026-12-19.md 3단계): 플러그인이 {@code getSpawner().nextSpawnData.entityToSpawn()} 로 받은 태그를
 * 고치면(바닐라에서는 스포너가 그 객체를 그대로 쥐고 있어 곧바로 스포너에 반영된다) 바뀔 때마다 {@code onChange} 가 불려 서버 스포너에 통째로 되쓴다.
 * 중첩 묶음은 같은 콜백을 공유하는 쓰기 통과 사본으로 바꿔 둔다(처음 읽을 때와 {@code put} 할 때). 한계: 목록({@code ListTag}) 안의 묶음을 고치는 것과
 * {@code put} 으로 넣은 뒤에도 플러그인이 쥐고 있는 원래 묶음을 고치는 것은 반영되지 않는다(넣을 때 사본으로 바뀐다). {@code copy()} 는 평범한 태그를 돌려준다(바닐라처럼 끊어진 사본).
 */
final class NmsWatchedTags {
    private NmsWatchedTags() {}

    /** {@code src} 의 깊은 쓰기 통과 사본. */
    static CompoundTag watch(CompoundTag src, Runnable onChange) {
        return new Watched(new WatchedMap(onChange, src));
    }

    private static final class Watched extends CompoundTag {
        private final WatchedMap map;

        Watched(WatchedMap map) { super(map); this.map = map; }

        boolean watchedBy(Runnable cb) { return map.onChange == cb; }
    }

    private static final class WatchedMap extends HashMap<String, Tag> {
        private final transient Runnable onChange;

        WatchedMap(Runnable onChange, CompoundTag src) {
            this.onChange = onChange;
            for (Map.Entry<String, Tag> e : src.tags.entrySet()) super.put(e.getKey(), wrap(e.getValue()));
        }

        private Tag wrap(Tag t) {
            if (t instanceof Watched w && w.watchedBy(onChange)) return t;
            return t instanceof CompoundTag c ? new Watched(new WatchedMap(onChange, c)) : t;
        }

        @Override public Tag put(String k, Tag v) { Tag p = super.put(k, wrap(v)); onChange.run(); return p; }

        @Override public void putAll(Map<? extends String, ? extends Tag> m) {
            m.forEach((k, v) -> super.put(k, wrap(v)));
            onChange.run();
        }

        @Override public Tag putIfAbsent(String k, Tag v) {
            Tag p = super.putIfAbsent(k, wrap(v));
            if (p == null) onChange.run();
            return p;
        }

        @Override public Tag remove(Object k) { boolean had = containsKey(k); Tag p = super.remove(k); if (had) onChange.run(); return p; }

        @Override public boolean remove(Object k, Object v) { boolean r = super.remove(k, v); if (r) onChange.run(); return r; }

        @Override public void clear() { boolean had = !isEmpty(); super.clear(); if (had) onChange.run(); }

        @Override public Tag replace(String k, Tag v) { Tag p = super.replace(k, wrap(v)); if (p != null) onChange.run(); return p; }

        @Override public Tag compute(String k, BiFunction<? super String, ? super Tag, ? extends Tag> f) {
            Tag r = super.compute(k, (kk, old) -> { Tag n = f.apply(kk, old); return n == null ? null : wrap(n); });
            onChange.run();
            return r;
        }

        @Override public Tag computeIfAbsent(String k, Function<? super String, ? extends Tag> f) {
            boolean had = containsKey(k);
            Tag r = super.computeIfAbsent(k, kk -> { Tag n = f.apply(kk); return n == null ? null : wrap(n); });
            if (!had && r != null) onChange.run();
            return r;
        }

        @Override public Tag merge(String k, Tag v, BiFunction<? super Tag, ? super Tag, ? extends Tag> f) {
            Tag r = super.merge(k, wrap(v), (a, b) -> { Tag n = f.apply(a, b); return n == null ? null : wrap(n); });
            onChange.run();
            return r;
        }
    }
}
