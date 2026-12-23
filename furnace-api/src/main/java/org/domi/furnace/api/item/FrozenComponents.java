// 아이템 컴포넌트 맵(이름 → SNBT, 이름순)의 바뀌지 않는 꼴. 스택끼리 베끼지 않고 같은 맵을 나눠 갖는다.
// 서버가 이 맵을 자기 값으로 풀어 둔 것도 여기 붙여 둔다 — 같은 아이템을 다시 넣거나 견줄 때 SNBT 를 또 읽지 않게.
package org.domi.furnace.api.item;

import java.util.AbstractMap;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** 서버 구현 전용. 플러그인은 {@link ItemStack#components()} 의 {@link Map} 으로만 쓴다. */
public final class FrozenComponents extends AbstractMap<String, String> {

    private final Map<String, String> map;
    /** 서버가 풀어 둔 값(불변 객체만 — final 필드 규칙으로 경합 공개해도 안전하다). 없으면 null. */
    private Object compiled;

    private FrozenComponents(TreeMap<String, String> own) { this.map = Collections.unmodifiableMap(own); }

    /** 이미 바뀌지 않는 꼴이면 그대로, 아니면 베껴서. */
    public static Map<String, String> of(Map<String, String> m) {
        if (m instanceof FrozenComponents) return m;
        return m.isEmpty() ? Map.of() : new FrozenComponents(new TreeMap<>(m));
    }

    /** 넘긴 맵을 베끼지 않고 갖는다 — 부른 쪽은 그 뒤로 고치면 안 된다. */
    public static Map<String, String> adopt(TreeMap<String, String> own) { return own.isEmpty() ? Map.of() : new FrozenComponents(own); }

    private int reads;

    /** 풀지 않은 채 읽은 횟수(대충 세면 된다). */
    public int countRead() { return reads < 1000 ? ++reads : reads; }

    public Object compiled() { return compiled; }

    public void compiled(Object value) { compiled = value; }

    @Override public Set<Map.Entry<String, String>> entrySet() { return map.entrySet(); }

    @Override public Set<String> keySet() { return map.keySet(); }

    @Override public java.util.Collection<String> values() { return map.values(); }

    @Override public int size() { return map.size(); }

    @Override public String get(Object key) { return map.get(key); }

    @Override public boolean containsKey(Object key) { return map.containsKey(key); }
}
