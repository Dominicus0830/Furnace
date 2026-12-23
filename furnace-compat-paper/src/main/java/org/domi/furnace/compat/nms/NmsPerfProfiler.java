package org.domi.furnace.compat.nms;

import java.util.function.Supplier;
import org.domi.furnace.compat.CompatInternals;

/**
 * /perf 기록 중 {@code MinecraftServer#getProfiler} 가 주는 프로파일러(2026-12-18): 플러그인의 push·pop·센 값을 서버 /perf 보고서로 보낸다.
 * 기록이 끝나면 서버가 받지 않으므로(아무것도 안 함) 들고 있던 플러그인이 계속 불러도 된다. 틱 표시·차트 표지는 서버가 재므로 무시한다.
 */
public final class NmsPerfProfiler implements net.minecraft.util.profiling.ProfilerFiller {

    public static final NmsPerfProfiler INSTANCE = new NmsPerfProfiler();

    private NmsPerfProfiler() {}

    @Override public void startTick() {}

    @Override public void endTick() {}

    @Override public void push(String name) { CompatInternals.get().perfPush(name); }

    @Override public void push(Supplier<String> name) { CompatInternals.get().perfPush(name.get()); }

    @Override public void pop() { CompatInternals.get().perfPop(); }

    @Override public void popPush(String name) {
        pop();
        push(name);
    }

    @Override public void popPush(Supplier<String> name) {
        pop();
        push(name);
    }

    @Override public void markForCharting(net.minecraft.util.profiling.metrics.MetricCategory category) {}

    @Override public void incrementCounter(String name, int amount) { CompatInternals.get().perfCount(name, amount); }

    @Override public void incrementCounter(Supplier<String> name, int amount) { CompatInternals.get().perfCount(name.get(), amount); }
}
