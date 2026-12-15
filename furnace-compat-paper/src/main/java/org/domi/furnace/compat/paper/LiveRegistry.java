package org.domi.furnace.compat.paper;

import java.util.Collection;
import java.util.Iterator;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

/** 값 목록을 부를 때마다 다시 보는 레지스트리(서버 시작 때 플러그인이 항목을 더하는 것: 게임 이벤트). */
public final class LiveRegistry<T extends Keyed> implements Registry<T> {

    private final Class<T> type;
    private final Supplier<Collection<T>> values;

    public LiveRegistry(final Class<T> type, final Supplier<Collection<T>> values) {
        this.type = type;
        this.values = values;
    }

    @Override
    public T get(final NamespacedKey key) {
        for (final T v : this.values.get()) if (key.equals(v.getKey())) return v;
        return null;
    }

    @Override
    public Stream<T> stream() { return this.values.get().stream(); }

    @Override
    public Iterator<T> iterator() { return this.values.get().iterator(); }

    @Override
    public String toString() { return "Registry[" + this.type.getSimpleName() + "]"; }
}
