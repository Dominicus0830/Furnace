package net.minecraft.util.context;

import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

/** 키마다 값 하나를 담는 문맥(바닐라 {@code ContextMap}). 없는 키를 {@code getOrThrow} 로 찾으면 키 이름을 담아 던진다. */
class ContextMap {

    private final Map<ContextKey<?>, Object> params;

    ContextMap(Map<ContextKey<?>, Object> params) { this.params = params; }

    public boolean has(ContextKey<?> key) { return params.containsKey(key); }

    @SuppressWarnings("unchecked")
    public <T> T getOrThrow(ContextKey<T> key) {
        T value = (T) params.get(key);
        if (value == null) throw new NoSuchElementException(key.name().toString());
        return value;
    }

    @SuppressWarnings("unchecked")
    public <T> T getOptional(ContextKey<T> key) { return (T) params.get(key); }

    @SuppressWarnings("unchecked")
    public <T> T getOrDefault(ContextKey<T> key, T fallback) { return (T) params.getOrDefault(key, fallback); }

    public static class Builder {
        private final Map<ContextKey<?>, Object> params = new IdentityHashMap<>();

        public <T> Builder withParameter(ContextKey<T> key, T value) {
            params.put(key, value);
            return this;
        }

        public <T> Builder withOptionalParameter(ContextKey<T> key, T value) {
            if (value == null) params.remove(key);
            else params.put(key, value);
            return this;
        }

        @SuppressWarnings("unchecked")
        public <T> T getParameter(ContextKey<T> key) {
            T value = (T) params.get(key);
            if (value == null) throw new NoSuchElementException(key.name().toString());
            return value;
        }

        @SuppressWarnings("unchecked")
        public <T> T getOptionalParameter(ContextKey<T> key) { return (T) params.get(key); }

        private static Set<ContextKey<?>> difference(Set<ContextKey<?>> a, Set<ContextKey<?>> b) {
            Set<ContextKey<?>> out = new LinkedHashSet<>(a);
            out.removeAll(b);
            return out;
        }

        public ContextMap create(ContextKeySet set) {
            Set<ContextKey<?>> notAllowed = difference(params.keySet(), set.allowed());
            if (!notAllowed.isEmpty()) throw new IllegalArgumentException("Parameters not allowed in this parameter set: " + notAllowed);
            Set<ContextKey<?>> missing = difference(set.required(), params.keySet());
            if (!missing.isEmpty()) throw new IllegalArgumentException("Missing required parameters: " + missing);
            return new ContextMap(params);
        }
    }
}
