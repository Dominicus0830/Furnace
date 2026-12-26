package co.aikar.timings;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Paper API {@code TimingsManager}. 시간 측정이 늘 꺼진 상태({@link Timings})라 다시 확인·비우기는 할 일이 없다. 블록을 한꺼번에 바꾸는 플러그인이
 * 리플렉션으로 {@code recheckEnabled} 를 찾는다. 재는 틱 핸들러 필드(FULL_SERVER_TICK·TIMINGS_TICK)는 잴 것이 없어 두지 않는다.
 */
public final class TimingsManager {
    public static final Timing PLUGIN_GROUP_HANDLER = NullTimingHandler.NULL;
    public static String url = "https://timings.aikar.co/";
    public static List<String> hiddenConfigs = new ArrayList<>();
    public static boolean privacy = false;

    private TimingsManager() {}

    static void reset() {}

    static void tick() {}

    static void stopServer() {}

    static void recheckEnabled() {}

    static void resetTimings() {}

    public static Timing getCommandTiming(String pluginName, Command command) { return NullTimingHandler.NULL; }

    /** 그 클래스를 읽은 플러그인. 플러그인의 클래스가 아니면 null. */
    public static Plugin getPluginByClassloader(Class<?> clazz) {
        if (clazz == null) return null;
        try {
            return JavaPlugin.getProvidingPlugin(clazz);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return null;
        }
    }
}
