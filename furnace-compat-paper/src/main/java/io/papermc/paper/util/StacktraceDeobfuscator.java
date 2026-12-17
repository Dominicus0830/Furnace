package io.papermc.paper.util;

/**
 * Paper {@code StacktraceDeobfuscator}(1.21.1) — Spigot 이름 실행(reobf)일 때만 스택을 Mojang 이름으로 되돌린다.
 * Furnace 는 Mojang 이름 런타임이라 {@link MappingEnvironment#reobf()} 가 늘 거짓이고, Paper 몸통도 그때는 입력을 그대로 돌려준다.
 */
public enum StacktraceDeobfuscator {
    INSTANCE;

    public void deobfuscateThrowable(final Throwable throwable) {
        if (!MappingEnvironment.reobf()) return;
    }

    public StackTraceElement[] deobfuscateStacktrace(final StackTraceElement[] traces) {
        return traces;
    }
}
