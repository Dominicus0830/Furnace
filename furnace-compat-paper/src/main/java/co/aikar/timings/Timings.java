package co.aikar.timings;

import org.bukkit.plugin.Plugin;

/**
 * Paper 시간 측정 API. Paper 기본값(timings.enabled=false)처럼 꺼진 상태라, 받은 {@link Timing} 의 시작·멈춤은 아무 일도 하지 않는다.
 */
public final class Timings {

    public static final Timing NULL_HANDLER = NullTimingHandler.NULL;
    /** 늘 꺼져 있다(Paper 의 {@code timings.enabled=false}). */
    static boolean timingsEnabled = false;
    static boolean verboseEnabled = false;

    private Timings() {}

    public static Timing of(Plugin plugin, String name) { return NULL_HANDLER; }

    public static Timing of(Plugin plugin, String name, Timing groupHandler) { return NULL_HANDLER; }

    public static Timing ofStart(Plugin plugin, String name) { return NULL_HANDLER; }

    public static Timing ofStart(Plugin plugin, String name, Timing groupHandler) { return NULL_HANDLER; }

    public static boolean isTimingsEnabled() { return timingsEnabled; }

    public static void setTimingsEnabled(boolean enabled) {}

    public static boolean isVerboseTimingsEnabled() { return verboseEnabled; }

    public static void setVerboseTimingsEnabled(boolean enabled) {}

    public static void reset() {}

    // 서버는 Timings 를 재지 않는다. 설정값만 Paper 처럼 지니고, 보고 요청은 받기만 한다.
    private static int historyInterval = -1;
    private static int historyLength = -1;

    public static net.kyori.adventure.text.Component deprecationMessage() {
        return net.kyori.adventure.text.Component.text()
                .color(net.kyori.adventure.text.format.TextColor.color(0xf3ef91))
                .append(net.kyori.adventure.text.Component.text("[!] The timings profiler has been enabled but has been scheduled for removal from Paper in the future."))
                .append(net.kyori.adventure.text.Component.newline())
                .append(net.kyori.adventure.text.Component.text("    We recommend installing the spark profiler as a replacement: ")
                        .append(net.kyori.adventure.text.Component.text()
                                .content("https://spark.lucko.me/")
                                .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl("https://spark.lucko.me/"))))
                .append(net.kyori.adventure.text.Component.newline())
                .append(net.kyori.adventure.text.Component.text("    For more information please visit: ")
                        .append(net.kyori.adventure.text.Component.text()
                                .content("https://github.com/PaperMC/Paper/issues/8948")
                                .clickEvent(net.kyori.adventure.text.event.ClickEvent.openUrl("https://github.com/PaperMC/Paper/issues/8948"))))
                .build();
    }

    public static int getHistoryInterval() { return historyInterval; }

    public static void setHistoryInterval(int interval) {
        historyInterval = Math.max(20 * 60, interval);
        if (historyLength != -1) setHistoryLength(historyLength);
    }

    public static int getHistoryLength() { return historyLength; }

    public static void setHistoryLength(int length) {
        int maxLength = System.getProperty("timings.bypassMax") != null ? Integer.MAX_VALUE : historyInterval * 12;
        historyLength = Math.max(Math.min(maxLength, length), historyInterval);
    }

    public static void generateReport(org.bukkit.command.CommandSender sender) {}

    public static void generateReport(TimingsReportListener sender) {
        com.google.common.base.Preconditions.checkNotNull(sender);
    }

    static TimingHandler ofSafe(String name) { return ofSafe(null, name, null); }

    static Timing ofSafe(Plugin plugin, String name) {
        Timing pluginHandler = null;
        if (plugin != null) {
            pluginHandler = ofSafe(plugin.getName(), "Combined Total", TimingsManager.PLUGIN_GROUP_HANDLER);
        }
        return ofSafe(plugin != null ? plugin.getName() : "Minecraft - Invalid Plugin", name, pluginHandler);
    }

    static TimingHandler ofSafe(String name, Timing groupHandler) { return ofSafe(null, name, groupHandler); }

    static TimingHandler ofSafe(String groupName, String name, Timing groupHandler) {
        return TimingsManager.getHandler(groupName, name, groupHandler);
    }
}
