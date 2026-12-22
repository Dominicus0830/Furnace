// 공개 API SharedData: 키 → (주인, 값). 주인 확인과 쓰기를 ConcurrentHashMap.compute 안에서 함께 한다.
package org.domi.furnace.server.plugin;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.api.service.SharedData;

final class SharedDataImpl implements SharedData {
    private record Entry(FurnacePlugin owner, Object value) {}

    private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

    @Override
    public void put(FurnacePlugin plugin, String key, Object value) {
        Objects.requireNonNull(value, "value");
        update(plugin, key, old -> value);
    }

    @Override
    public void update(FurnacePlugin plugin, String key, UnaryOperator<Object> change) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(change, "change");
        entries.compute(check(key), (k, e) -> {
            if (e != null && e.owner() != plugin) throw new IllegalStateException("key is owned by another plugin: " + k);
            Object next = change.apply(e == null ? null : e.value());
            return next == null ? null : new Entry(plugin, next);
        });
    }

    @Override
    public Optional<Object> get(String key) {
        Entry e = entries.get(check(key));
        return e == null ? Optional.empty() : Optional.of(e.value());
    }

    @Override
    public boolean remove(FurnacePlugin plugin, String key) {
        Entry e = entries.get(check(key));
        return e != null && e.owner() == plugin && entries.remove(key, e);
    }

    @Override
    public Set<String> keys() { return Set.copyOf(entries.keySet()); }

    @Override
    public Optional<String> owner(String key) {
        Entry e = entries.get(check(key));
        return e == null ? Optional.empty() : Optional.of(EventBusImpl.nameOf(e.owner()));
    }

    void removeAll(FurnacePlugin plugin) { entries.values().removeIf(e -> e.owner() == plugin); }

    private static String check(String key) {
        Objects.requireNonNull(key, "key");
        int colon = key.indexOf(':');
        if (colon <= 0 || colon == key.length() - 1) throw new IllegalArgumentException("key must be namespace:name: " + key);
        return key;
    }
}
