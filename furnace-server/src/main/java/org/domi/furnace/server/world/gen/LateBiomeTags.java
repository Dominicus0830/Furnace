// 시작 뒤 플러그인이 바꾼 바이옴 태그 구성원(Paper 에서 WritableRegistry#bindTags 로 태그를 다시 묶는 길 — Terra 가 자기 바이옴을
// 바닐라 부모 바이옴의 태그에 넣는다). 서버 전체 하나다. 데이터 팩·내장 태그 위에 더한 것·뺀 것만 들고, 구조물 정의의 바이옴 집합과
// 전리품·명령의 태그 조회가 이것을 함께 본다.
package org.domi.furnace.server.world.gen;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class LateBiomeTags {

    private LateBiomeTags() {}

    // 태그 이름(네임스페이스 포함, '#' 없음) → 더한 바이옴 / 뺀 바이옴
    private static final Map<String, Set<String>> ADDED = new ConcurrentHashMap<>();
    private static final Map<String, Set<String>> REMOVED = new ConcurrentHashMap<>();
    private static volatile boolean any;

    /** 태그에 바이옴을 넣는다(뺐던 것이면 되돌린다). */
    public static synchronized void add(String tag, String biome) {
        Set<String> r = REMOVED.get(tag);
        if (r != null && r.remove(biome)) return;
        ADDED.computeIfAbsent(tag, k -> ConcurrentHashMap.newKeySet()).add(biome);
        any = true;
    }

    /** 태그에서 바이옴을 뺀다(더했던 것이면 되돌린다). */
    public static synchronized void remove(String tag, String biome) {
        Set<String> a = ADDED.get(tag);
        if (a != null && a.remove(biome)) return;
        REMOVED.computeIfAbsent(tag, k -> ConcurrentHashMap.newKeySet()).add(biome);
        any = true;
    }

    /** 늦게 더한 것이 있는 태그 이름들. */
    public static Set<String> addedTags() { return Set.copyOf(ADDED.keySet()); }

    /** 바뀐 것이 하나라도 있는가. */
    public static boolean any() { return any; }

    /** base(데이터 팩·내장 태그 구성원)에 늦은 변경을 얹은 구성원(순서: base 순서 뒤에 더한 것). */
    public static List<String> apply(String tag, List<String> base) {
        if (!any) return base;
        Set<String> a = ADDED.get(tag), r = REMOVED.get(tag);
        if ((a == null || a.isEmpty()) && (r == null || r.isEmpty())) return base;
        LinkedHashSet<String> out = new LinkedHashSet<>(base);
        if (r != null) out.removeAll(r);
        if (a != null) out.addAll(a);
        return List.copyOf(out);
    }

    /** 시험용: 비운다. */
    public static synchronized void reset() {
        ADDED.clear();
        REMOVED.clear();
        any = false;
    }

    /** 내장 태그로 푼 바이옴 집합 + 그 태그들의 늦은 변경을 보는 살아 있는 집합(구조물 정의의 biomes). */
    public static Set<String> view(Set<String> base, List<String> tags) {
        return tags.isEmpty() ? base : new View(base, List.copyOf(tags));
    }

    private static final class View extends AbstractSet<String> {
        private final Set<String> base;
        private final List<String> tags;

        View(Set<String> base, List<String> tags) {
            this.base = base;
            this.tags = tags;
        }

        @Override
        public boolean contains(Object o) {
            if (!any) return base.contains(o);
            for (String t : tags) {
                Set<String> a = ADDED.get(t);
                if (a != null && a.contains(o)) return true;
            }
            if (!base.contains(o)) return false;
            for (String t : tags) {
                Set<String> r = REMOVED.get(t);
                if (r != null && r.contains(o)) return false;
            }
            return true;
        }

        private Set<String> snapshot() {
            if (!any) return base;
            LinkedHashSet<String> out = new LinkedHashSet<>();
            for (String b : base) if (contains(b)) out.add(b);
            for (String t : tags) {
                Set<String> a = ADDED.get(t);
                if (a != null) out.addAll(a);
            }
            return out;
        }

        @Override
        public Iterator<String> iterator() { return snapshot().iterator(); }

        @Override
        public int size() { return snapshot().size(); }
    }
}
