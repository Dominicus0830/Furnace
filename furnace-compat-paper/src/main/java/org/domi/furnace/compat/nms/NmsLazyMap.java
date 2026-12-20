package org.domi.furnace.compat.nms;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * 처음 닿을 때 채우는 정적 모음(12-20): Paper 는 블록·아이템 생성자가 부트스트랩 동안 채우는 정적 표(화분 내용물·염료·감염 블록 숙주)를
 * 레지스트리가 얼린 뒤에는 더 바꾸지 않는다. 껍데기에서는 생성자가 돌지 않으니 같은 내용을 레지스트리에서 다시 짠다 — 클래스 초기화가
 * 블록 표를 만드는 도중에 일어날 수 있어(블록 객체를 만들면 그 클래스가 초기화된다) 만들 때가 아니라 처음 쓸 때 짠다. 그 뒤로는 Paper 처럼 바뀌는 보통 표다.
 */
public final class NmsLazyMap<K, V> implements Map<K, V> {

    private final Supplier<Map<K, V>> fill;
    private volatile Map<K, V> map;

    public NmsLazyMap(Supplier<Map<K, V>> fill) { this.fill = fill; }

    private Map<K, V> m() {
        Map<K, V> m = map;
        if (m == null) {
            synchronized (this) {
                m = map;
                if (m == null) map = m = fill.get();
            }
        }
        return m;
    }

    @Override public int size() { return m().size(); }
    @Override public boolean isEmpty() { return m().isEmpty(); }
    @Override public boolean containsKey(Object k) { return m().containsKey(k); }
    @Override public boolean containsValue(Object v) { return m().containsValue(v); }
    @Override public V get(Object k) { return m().get(k); }
    @Override public V put(K k, V v) { return m().put(k, v); }
    @Override public V remove(Object k) { return m().remove(k); }
    @Override public void putAll(Map<? extends K, ? extends V> all) { m().putAll(all); }
    @Override public void clear() { m().clear(); }
    @Override public Set<K> keySet() { return m().keySet(); }
    @Override public Collection<V> values() { return m().values(); }
    @Override public Set<Entry<K, V>> entrySet() { return m().entrySet(); }
    @Override public boolean equals(Object o) { return m().equals(o); }
    @Override public int hashCode() { return m().hashCode(); }
    @Override public String toString() { return m().toString(); }
}
