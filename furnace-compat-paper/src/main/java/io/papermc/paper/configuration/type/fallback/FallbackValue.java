package io.papermc.paper.configuration.type.fallback;

import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntSupplier;

/**
 * Paper 설정의 "값 또는 다른 설정에서 오는 기본값"(Paper 1.21.1 {@code FallbackValue} 몸통 그대로). Paper 는 문맥 지도에 Spigot 월드 설정·서버 객체를 넣고
 * 하위 클래스가 거기서 기본값을 읽는다. Furnace 는 그 객체들 대신 같은 값을 주는 {@link IntSupplier} 를 넣는다(하위 클래스 주석 참고).
 * 설정 직렬화기(configurate)는 없다.
 */
public abstract class FallbackValue {
    private static final String DEFAULT_VALUE = "default";
    /** Paper: Spigot 월드 설정. Furnace: 그 설정에서 읽던 값을 주는 IntSupplier. */
    static final ContextKey<IntSupplier> SPIGOT_WORLD_CONFIG = new ContextKey<>("SpigotWorldConfig");
    /** Paper: 서버 객체 공급자. Furnace: 그 서버에서 읽던 값을 주는 IntSupplier. */
    static final ContextKey<IntSupplier> MINECRAFT_SERVER = new ContextKey<>("MinecraftServer");

    private final Map<ContextKey<?>, Object> contextMap;

    protected FallbackValue(Map<ContextKey<?>, Object> contextMap) {
        for (ContextKey<?> key : required()) {
            if (!contextMap.containsKey(key)) throw new IllegalArgumentException(contextMap + " is missing " + key);
        }
        this.contextMap = contextMap;
    }

    protected abstract String serialize();

    protected abstract Set<ContextKey<?>> required();

    @SuppressWarnings("unchecked")
    protected <T> T get(ContextKey<T> key) {
        return (T) Objects.requireNonNull(contextMap.get(key), "Missing " + key);
    }

    public abstract static class Int extends FallbackValue {
        private final OptionalInt value;

        Int(Map<ContextKey<?>, Object> contextMap, OptionalInt value) {
            super(contextMap);
            this.value = value.isEmpty() ? value : process(value.getAsInt());
        }

        public int value() { return value.orElseGet(this::fallback); }

        @Override
        protected final String serialize() { return value.isPresent() ? String.valueOf(value.getAsInt()) : DEFAULT_VALUE; }

        protected OptionalInt process(int value) { return OptionalInt.of(value); }

        protected abstract int fallback();
    }

    static class ContextKey<T> {
        private final String name;

        ContextKey(String name) { this.name = name; }

        @Override
        public String toString() { return name; }

        Map<ContextKey<?>, Object> singleton(T value) { return Map.of(this, value); }
    }
}
