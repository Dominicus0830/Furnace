package io.papermc.paper.configuration.type.fallback;

import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntSupplier;

/**
 * Paper 화살 사라짐 시간(Paper 1.21.1 {@code ArrowDespawnRate} 몸통). 기본값은 Paper 처럼 Spigot 월드 설정의 {@code arrow-despawn-rate} 다.
 * Furnace 의 화살은 바닐라 그대로 박힌 지 1200틱 뒤 사라지고(spigot.yml 기본값도 1200) 바꾸는 설정이 없어, 문맥에 그 값을 넣는다.
 */
public class ArrowDespawnRate extends FallbackValue.Int {
    /** Furnace 화살 사라짐 시간(서버 {@code AbstractArrow} 의 1200틱 = Spigot {@code arrow-despawn-rate} 기본값). */
    static final int FURNACE_ARROW_DESPAWN_TICKS = 1200;

    private ArrowDespawnRate(Map<ContextKey<?>, Object> contextMap) { super(contextMap, OptionalInt.empty()); }

    @Override
    protected OptionalInt process(int value) { return Util.negToDef(value); }

    @Override
    public Set<ContextKey<?>> required() { return Set.of(SPIGOT_WORLD_CONFIG); }

    @Override
    protected int fallback() { return get(SPIGOT_WORLD_CONFIG).getAsInt(); }

    /** Paper {@code def(SpigotWorldConfig)} 자리: 이 서버 월드의 기본 화살 사라짐 시간. */
    public static ArrowDespawnRate furnaceDefault() {
        return new ArrowDespawnRate(SPIGOT_WORLD_CONFIG.singleton((IntSupplier) () -> FURNACE_ARROW_DESPAWN_TICKS));
    }
}
