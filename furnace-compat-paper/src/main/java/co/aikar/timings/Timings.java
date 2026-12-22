package co.aikar.timings;

import org.bukkit.plugin.Plugin;

/**
 * Paper 시간 측정 API. Paper 기본값(timings.enabled=false)처럼 꺼진 상태라, 받은 {@link Timing} 의 시작·멈춤은 아무 일도 하지 않는다.
 */
public final class Timings {

    public static final Timing NULL_HANDLER = NullTimingHandler.NULL;

    private Timings() {}

    public static Timing of(Plugin plugin, String name) { return NULL_HANDLER; }

    public static Timing of(Plugin plugin, String name, Timing groupHandler) { return NULL_HANDLER; }

    public static Timing ofStart(Plugin plugin, String name) { return NULL_HANDLER; }

    public static Timing ofStart(Plugin plugin, String name, Timing groupHandler) { return NULL_HANDLER; }

    public static boolean isTimingsEnabled() { return false; }

    public static void setTimingsEnabled(boolean enabled) {}

    public static boolean isVerboseTimingsEnabled() { return false; }

    public static void setVerboseTimingsEnabled(boolean enabled) {}

    public static void reset() {}
}
