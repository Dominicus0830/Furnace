package io.papermc.paper.configuration.type.fallback;

import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.IntSupplier;
import org.domi.furnace.compat.CompatInternals;

/**
 * Paper 청크 자동 저장 주기(Paper 1.21.1 {@code AutosavePeriod} 몸통). 기본값은 Paper 처럼 서버의 자동 저장 주기
 * ({@code MinecraftServer.autosavePeriod} = bukkit.yml {@code ticks-per.autosave})이고, Furnace 에서는 서버 설정 {@code autosave-ticks} 다.
 */
public class AutosavePeriod extends FallbackValue.Int {
    private AutosavePeriod(Map<ContextKey<?>, Object> contextMap) { super(contextMap, OptionalInt.empty()); }

    @Override
    protected OptionalInt process(int value) { return Util.negToDef(value); }

    @Override
    protected Set<ContextKey<?>> required() { return Set.of(MINECRAFT_SERVER); }

    @Override
    protected int fallback() { return get(MINECRAFT_SERVER).getAsInt(); }

    public static AutosavePeriod def() {
        return new AutosavePeriod(MINECRAFT_SERVER.singleton((IntSupplier) () -> CompatInternals.get().autosavePeriodTicks()));
    }
}
