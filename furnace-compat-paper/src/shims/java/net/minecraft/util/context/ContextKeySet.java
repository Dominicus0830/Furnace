package net.minecraft.util.context;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 전리품 매개변수 묶음(바닐라 {@code ContextKeySet} — 필수·허용 키). 바닐라는 식별 집합을 쓰므로 {@code toString} 순서가 실행마다 다를 수 있다.
 * 여기서는 넣은 순서다.
 */
class ContextKeySet {

    private final Set<ContextKey<?>> required;
    private final Set<ContextKey<?>> all;

    ContextKeySet(Set<ContextKey<?>> required, Set<ContextKey<?>> optional) {
        this.required = Collections.unmodifiableSet(new LinkedHashSet<>(required));
        Set<ContextKey<?>> a = new LinkedHashSet<>(required);
        a.addAll(optional);
        this.all = Collections.unmodifiableSet(a);
    }

    public Set<ContextKey<?>> required() { return required; }

    public Set<ContextKey<?>> allowed() { return all; }

    @Override
    public String toString() {
        return "[" + all.stream().map(p -> (required.contains(p) ? "!" : "") + p.name()).collect(Collectors.joining(", ")) + "]";
    }

    public static class Builder {
        private final Set<ContextKey<?>> required = new LinkedHashSet<>();
        private final Set<ContextKey<?>> optional = new LinkedHashSet<>();

        public Builder required(ContextKey<?> param) {
            if (optional.contains(param)) throw new IllegalArgumentException("Parameter " + param.name() + " is already optional");
            required.add(param);
            return this;
        }

        public Builder optional(ContextKey<?> param) {
            if (required.contains(param)) throw new IllegalArgumentException("Parameter " + param.name() + " is already required");
            optional.add(param);
            return this;
        }

        public ContextKeySet build() { return new ContextKeySet(required, optional); }
    }
}
