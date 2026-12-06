package org.domi.furnace.compat.paper;

import java.util.AbstractList;
import java.util.List;
import java.util.RandomAccess;
import java.util.function.Function;

/** 바탕 목록을 다른 형으로 비추는 쓰기 가능한 보기(Paper io.papermc.paper.util.TransformingRandomAccessList 와 같은 뜻). */
public final class TransformingList<F, T> extends AbstractList<T> implements RandomAccess {

    private final List<F> backing;
    private final Function<? super F, ? extends T> to;
    private final Function<? super T, ? extends F> from;

    public TransformingList(List<F> backing, Function<? super F, ? extends T> to, Function<? super T, ? extends F> from) {
        this.backing = backing;
        this.to = to;
        this.from = from;
    }

    @Override public T get(int i) { return to.apply(backing.get(i)); }

    @Override public int size() { return backing.size(); }

    @Override public T set(int i, T v) { return to.apply(backing.set(i, from.apply(v))); }

    @Override public void add(int i, T v) { backing.add(i, from.apply(v)); }

    @Override public T remove(int i) { return to.apply(backing.remove(i)); }

    @Override public void clear() { backing.clear(); }
}
