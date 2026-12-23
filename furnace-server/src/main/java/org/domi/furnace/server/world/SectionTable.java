// 구역 키 → 구역 표(Regionizer). 청크 주인 찾기는 틱에서 가장 자주 부르는 조회라, 읽기가 상자(Long)·노드를 거치지 않고 배열 칸 하나만 보게 한다.
// ConcurrentHashMap<Long, …> 은 구역 좌표의 해시(x ^ z)가 몇십 칸에 몰려 나무를 타고, 키를 섞어 고르게 펴면 노드·상자가 흩어져 캐시를 놓쳤다.
// 쓰기는 Regionizer 잠금 안에서만, 읽기는 어느 스레드서나 잠금 없이. 읽는 쪽은 넣기·빼기와 겹치면 그 앞이나 뒤의 답을 본다(ConcurrentHashMap 과 같다).
package org.domi.furnace.server.world;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.function.Consumer;

final class SectionTable {

    /** 빈 칸 표시. 구역 좌표는 청크 좌표(블록 좌표 int >> 4)를 다시 나눈 것이라 이 키가 될 수 없다. */
    private static final long EMPTY = Long.MIN_VALUE;
    private static final VarHandle KEY = MethodHandles.arrayElementVarHandle(long[].class);
    private static final VarHandle VAL = MethodHandles.arrayElementVarHandle(Regionizer.Section[].class);

    private record Table(long[] keys, Regionizer.Section[] vals, int shift) {
        static Table of(int size) {
            long[] k = new long[size];
            java.util.Arrays.fill(k, EMPTY);
            return new Table(k, new Regionizer.Section[size], 64 - Integer.numberOfTrailingZeros(size));
        }
    }

    private volatile Table table = Table.of(64);
    /** 키가 찬 칸(뺀 자리 포함)과 살아 있는 구역 수. 잠금 안. */
    private int used, size;

    private static int home(long key, int shift) { return (int) (key * 0x9E3779B97F4A7C15L >>> shift); }

    /** 없으면 null. */
    Regionizer.Section get(long key) {
        Table t = table;
        long[] keys = t.keys;
        int m = keys.length - 1;
        for (int i = home(key, t.shift); ; i = i + 1 & m) {
            long k = (long) KEY.getAcquire(keys, i);
            if (k == key) return (Regionizer.Section) VAL.getAcquire(t.vals, i);   // 뺀 자리면 null
            if (k == EMPTY) return null;
        }
    }

    /** 넣거나 바꾼다(잠금 안). */
    void put(long key, Regionizer.Section s) {
        if (key == EMPTY) throw new IllegalArgumentException("section key out of range");
        Table t = table;
        int m = t.keys.length - 1, i = home(key, t.shift);
        while (t.keys[i] != key && t.keys[i] != EMPTY) i = i + 1 & m;
        if (t.keys[i] == key) {
            if (t.vals[i] == null) size++;
            VAL.setRelease(t.vals, i, s);
            return;
        }
        if ((used + 1) * 2 > t.keys.length) {   // 반을 넘게 차면 뺀 자리를 치우며 새 배열로 — 읽는 쪽은 옛 배열을 끝까지 본다
            rebuild();
            put(key, s);
            return;
        }
        VAL.setRelease(t.vals, i, s);   // 값 먼저: 키가 보이면 값도 보인다
        KEY.setRelease(t.keys, i, key);
        used++;
        size++;
    }

    /** 뺀다(잠금 안). 키 자리는 남겨 두고(뒤 칸을 찾는 길이 끊기지 않게) 다시 짤 때 치운다. */
    void remove(long key) {
        Table t = table;
        int m = t.keys.length - 1;
        for (int i = home(key, t.shift); t.keys[i] != EMPTY; i = i + 1 & m) {
            if (t.keys[i] != key) continue;
            if (t.vals[i] != null) {
                size--;
                VAL.setRelease(t.vals, i, null);
            }
            return;
        }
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

    /** 지금 있는 구역마다(잠금 없이 부르면 그 사이 들고 난 것은 빠지거나 낄 수 있다). */
    void forEach(Consumer<Regionizer.Section> c) {
        Table t = table;
        for (int i = 0; i < t.vals.length; i++) {
            Regionizer.Section s = (Regionizer.Section) VAL.getAcquire(t.vals, i);
            if (s != null) c.accept(s);
        }
    }

    int size() { return size; }
}
