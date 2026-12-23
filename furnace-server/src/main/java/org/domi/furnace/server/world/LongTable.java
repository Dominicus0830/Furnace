// long 키(청크·구역 좌표) → 값 표. 틱에서 가장 자주 부르는 조회들이라 읽기가 상자(Long)·노드를 거치지 않고 배열 칸 하나만 보게 한다.
// ConcurrentHashMap<Long, …> 은 좌표 키의 해시(x ^ z)가 몇십 칸에 몰려 나무를 타고, 키를 섞어 고르게 펴면 노드·상자가 흩어져 캐시를 놓쳤다.
// 쓰기는 이 표의 잠금 안에서 하나씩, 읽기는 어느 스레드서나 잠금 없이. 읽는 쪽은 넣기·빼기와 겹치면 그 앞이나 뒤의 답을 본다(ConcurrentHashMap 과 같다).
// 도는 순서는 정해져 있지 않고 표를 다시 짤 때 바뀐다 — 순서가 결과에 닿는 곳에서는 정렬해서 쓴다.
package org.domi.furnace.server.world;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

final class LongTable<V> {

    /** 빈 칸 표시. 블록 좌표(int)에서 나온 청크·구역 좌표는 이 키가 될 수 없다. */
    private static final long EMPTY = Long.MIN_VALUE;
    private static final VarHandle KEY = MethodHandles.arrayElementVarHandle(long[].class);
    private static final VarHandle VAL = MethodHandles.arrayElementVarHandle(Object[].class);

    private record Table(long[] keys, Object[] vals, int shift) {
        static Table of(int size) {
            long[] k = new long[size];
            java.util.Arrays.fill(k, EMPTY);
            return new Table(k, new Object[size], 64 - Integer.numberOfTrailingZeros(size));
        }
    }

    private volatile Table table = Table.of(64);
    /** 키가 찬 칸 수(뺀 자리 포함). 잠금 안. */
    private int used;
    /** 살아 있는 값 수. 쓰기는 잠금 안, 읽기는 아무 스레드. */
    private volatile int size;

    private static int home(long key, int shift) { return (int) (key * 0x9E3779B97F4A7C15L >>> shift); }

    /** 없으면 null. */
    @SuppressWarnings("unchecked")
    V get(long key) {
        Table t = table;
        long[] keys = t.keys;
        int m = keys.length - 1;
        for (int i = home(key, t.shift); ; i = i + 1 & m) {
            long k = (long) KEY.getAcquire(keys, i);
            if (k == key) return (V) VAL.getAcquire(t.vals, i);   // 뺀 자리면 null
            if (k == EMPTY) return null;
        }
    }

    boolean containsKey(long key) { return get(key) != null; }

    int size() { return size; }

    boolean isEmpty() { return size == 0; }

    /** 넣거나 바꾼다. 앞 값(없었으면 null). */
    synchronized V put(long key, V v) {
        if (key == EMPTY) throw new IllegalArgumentException("chunk key out of range");
        java.util.Objects.requireNonNull(v);
        V old = get(key);
        if (old == null && (used + 1) * 2 > table.keys.length) rebuild();   // 반을 넘게 차면 뺀 자리를 치우며 새 배열로 — 읽는 쪽은 옛 배열을 끝까지 본다
        Table t = table;
        int m = t.keys.length - 1, i = home(key, t.shift);
        while (t.keys[i] != key && t.keys[i] != EMPTY) i = i + 1 & m;
        VAL.setRelease(t.vals, i, v);   // 값 먼저: 키가 보이면 값도 보인다
        if (t.keys[i] == EMPTY) {
            KEY.setRelease(t.keys, i, key);
            used++;
        }
        if (old == null) size++;
        return old;
    }

    /** 뺀다. 있던 값(없었으면 null). */
    V remove(long key) {
        if (get(key) == null) return null;   // 대부분의 부름은 없는 키다 — 잠그지 않는다
        synchronized (this) {
            V old = get(key);
            if (old != null) clearAt(key);
            return old;
        }
    }

    /** 지금 값이 v 일 때만 뺀다(ConcurrentHashMap.remove(k, v)). */
    boolean remove(long key, V v) {
        if (get(key) == null) return false;
        synchronized (this) {
            V old = get(key);
            if (old == null || !old.equals(v)) return false;
            clearAt(key);
            return true;
        }
    }

    /** 있는 키의 값을 비운다(잠금 안). 키 자리는 남겨 두고(뒤 칸을 찾는 길이 끊기지 않게) 다시 짤 때 치운다. */
    private void clearAt(long key) {
        Table t = table;
        int i = home(key, t.shift);
        while (t.keys[i] != key) i = i + 1 & t.keys.length - 1;
        VAL.setRelease(t.vals, i, null);
        size--;
    }

    /** 없으면 v, 있으면 f(앞 값, v) 를 넣고 그 값을 돌려준다. f 는 null 을 돌려주지 않는다. */
    synchronized V merge(long key, V v, BiFunction<? super V, ? super V, ? extends V> f) {
        V old = get(key);
        V now = old == null ? v : f.apply(old, v);
        put(key, now);
        return now;
    }

    /** 있으면 f(값) 으로 바꾼다(null 이면 뺀다). */
    synchronized void computeIfPresent(long key, UnaryOperator<V> f) {
        V old = get(key);
        if (old == null) return;
        V now = f.apply(old);
        if (now == null) clearAt(key);
        else put(key, now);
    }

    @SuppressWarnings("unchecked")
    synchronized void removeIf(Predicate<? super V> p) {
        Table t = table;
        for (int i = 0; i < t.vals.length; i++) {
            if (t.vals[i] == null || !p.test((V) t.vals[i])) continue;
            VAL.setRelease(t.vals, i, null);
            size--;
        }
    }

    synchronized void clear() {
        table = Table.of(64);
        used = size = 0;
    }

    private void rebuild() {
        Table old = table;
        int cap = 64;
        while (cap < (size + 1) * 4) cap <<= 1;
        Table t = Table.of(cap);
        for (int j = 0; j < old.keys.length; j++) {
            if (old.vals[j] == null) continue;
            int i = home(old.keys[j], t.shift);
            while (t.keys[i] != EMPTY) i = i + 1 & cap - 1;
            t.keys[i] = old.keys[j];
            t.vals[i] = old.vals[j];
        }
        used = size;
        table = t;
    }

    /** 지금 있는 값마다(잠금 없이 도므로 그 사이 들고 난 것은 빠지거나 낄 수 있다). */
    @SuppressWarnings("unchecked")
    void forEach(Consumer<? super V> c) {
        Object[] vals = table.vals;
        for (int i = 0; i < vals.length; i++) {
            V v = (V) VAL.getAcquire(vals, i);
            if (v != null) c.accept(v);
        }
    }

    /** 지금 있는 키(forEach 와 같은 성질). */
    long[] keys() {
        Table t = table;
        long[] out = new long[Math.max(16, size)];
        int n = 0;
        for (int i = 0; i < t.keys.length; i++) {
            if (VAL.getAcquire(t.vals, i) == null) continue;
            if (n == out.length) out = java.util.Arrays.copyOf(out, n * 2);
            out[n++] = (long) KEY.getAcquire(t.keys, i);
        }
        return java.util.Arrays.copyOf(out, n);
    }
}
