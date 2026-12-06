package org.domi.furnace.compat.paper;

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Entity#getScoreboardTags 가 돌려주는 집합: 읽기는 부를 때의 태그, add·remove 는 엔티티에 쓴다
 * (바닐라 HashSet 을 그대로 내주는 Paper 와 같은 효과).
 */
public final class ScoreboardTagView extends AbstractSet<String> {

    private final Supplier<Set<String>> now;
    private final Predicate<String> add, remove;

    public ScoreboardTagView(Supplier<Set<String>> now, Predicate<String> add, Predicate<String> remove) {
        this.now = now;
        this.add = add;
        this.remove = remove;
    }

    @Override
    public Iterator<String> iterator() {
        Iterator<String> it = now.get().iterator();
        return new Iterator<>() {
            String last;

            @Override public boolean hasNext() { return it.hasNext(); }

            @Override public String next() { return last = it.next(); }

            @Override
            public void remove() {
                if (last == null) throw new IllegalStateException();
                remove.test(last);
                last = null;
            }
        };
    }

    @Override public int size() { return now.get().size(); }

    @Override public boolean contains(Object o) { return now.get().contains(o); }

    @Override public boolean add(String tag) { return add.test(tag); }

    @Override public boolean remove(Object o) { return o instanceof String t && remove.test(t); }
}
