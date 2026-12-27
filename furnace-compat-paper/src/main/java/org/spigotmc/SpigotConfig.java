// Spigot 설정(spigot.yml)의 정적 값 자리. 플러그인은 이 클래스가 있는지로 "Spigot 계열 서버인가"를 판별하고(ProtocolLib Util.isUsingSpigot·
// 업데이트 확인, 여러 플러그인의 BungeeCord 감지), SpigotConfig.bungee 로 BungeeCord 포워딩 여부를 읽는다.
// Furnace 는 spigot.yml 을 읽지 않는다 — 같은 뜻의 Furnace 설정(furnace.properties bungeecord)에서 채운 값만 둔다.
package org.spigotmc;

import org.bukkit.configuration.file.YamlConfiguration;

public class SpigotConfig {

    /** settings.bungeecord — Furnace 의 furnace.properties bungeecord. */
    public static boolean bungee;

    /**
     * spigot.yml 내용 보기. Furnace 가 아는 키(settings.bungeecord)만 들어 있다 — 다른 키는 비어 있으니 기본값을 쓰는 읽기만 맞다.
     * 이 객체에 쓴 값은 서버에 반영되지 않는다.
     */
    public static YamlConfiguration config;

    // 그 밖의 값: spigot.yml 기본값 그대로(Furnace 동작은 기본 설정의 Paper 와 같다 — Paper 1.21.1 SpigotConfig 의 기본값 인자와 대조). 서버 몸통 복사가 읽는다.
    /** commands.log */
    public static boolean logCommands = true;
    /** commands.tab-complete */
    public static int tabComplete = 0;
    /** commands.send-namespaced — Furnace 의 같은 설정({@code /reload} 때 다시 읽는다). */
    public static boolean sendNamespaced = true;
    /** messages.unknown-command(Paper 기본 문구) */
    public static String unknownCommandMessage = "Unknown command. Type \"/help\" for help.";
    /** commands.spam-exclusions */
    public static java.util.List<String> spamExclusions = java.util.Arrays.asList("/skill");
    /** world-settings.default.below-zero-generation-in-existing-chunks — 옛 판 청크의 y 0 아래를 새로 만들지(청크 변환기가 읽는다) */
    public static boolean belowZeroGenerationInExistingChunks = true;
    /** commands.silent-commandblock-console */
    public static boolean silentCommandBlocks = false;
    /** messages.restart */
    public static String restartMessage = "Server is restarting";
    /** stats.disable-saving */
    public static boolean disableStatSaving = false;
    /** stats.forced-stats(기본은 빈 지도) */
    public static java.util.Map<net.minecraft.resources.ResourceLocation, Integer> forcedStats = new java.util.HashMap<>();
    /** settings.sample-count */
    public static int playerSample = 12;
    /** settings.player-shuffle */
    public static int playerShuffle = 0;
    /** settings.save-user-cache-on-stop-only */
    public static boolean saveUserCacheOnStopOnly = false;
    /** players.disable-saving */
    public static boolean disablePlayerDataSaving = false;

    /** messages.whitelist */
    public static String whitelistMessage = "You are not whitelisted on this server!";
    public static String serverFullMessage = "The server is full!";
    /** messages.outdated-client·outdated-server({0} = 서버 버전) */
    public static String outdatedClientMessage = "Outdated client! Please use {0}";
    public static String outdatedServerMessage = "Outdated server! I'm still on {0}";
    /** settings.user-cache-size */
    public static int userCacheCap = 1000;
    /** advancements.disable-saving */
    public static boolean disableAdvancementSaving = false;
    /** advancements.disabled */
    public static java.util.List<String> disabledAdvancements = java.util.Arrays.asList("minecraft:story/disabled");
    /** settings.moved-too-quickly-multiplier */
    public static double movedTooQuicklyMultiplier = 10.0;
    /** settings.moved-wrongly-threshold */
    public static double movedWronglyThreshold = 0.0625;
    /** settings.log-villager-deaths */
    public static boolean logVillagerDeaths = true;
    /** settings.log-named-deaths */
    public static boolean logNamedDeaths = true;

    static {
        org.domi.furnace.api.Furnace f = org.domi.furnace.api.Furnace.serverOrNull();
        bungee = f != null && f.bungeeCordForwarding();
        sendNamespaced = f == null || f.sendNamespacedCommands();
        if (f != null) {   // 서버가 실제로 쓰는 문구(furnace.properties). & 색 코드는 Spigot 처럼 § 로 바꿔 둔다
            var m = f.serverMessages();
            whitelistMessage = org.bukkit.ChatColor.translateAlternateColorCodes('&', m.whitelist());
            serverFullMessage = org.bukkit.ChatColor.translateAlternateColorCodes('&', m.serverFull());
            unknownCommandMessage = org.bukkit.ChatColor.translateAlternateColorCodes('&', m.unknownCommand());
            outdatedClientMessage = org.bukkit.ChatColor.translateAlternateColorCodes('&', m.outdatedClient());
            outdatedServerMessage = org.bukkit.ChatColor.translateAlternateColorCodes('&', m.outdatedServer());
        }
        config = new YamlConfiguration();
        config.set("settings.bungeecord", bungee);
        if (f != null) {
            var values = org.domi.furnace.compat.CompatInternals.of(f).paperSettings();
            movedTooQuicklyMultiplier = Double.parseDouble(values.getOrDefault("moved-too-quickly-multiplier", "10.0"));
            movedWronglyThreshold = Double.parseDouble(values.getOrDefault("moved-wrongly-threshold", "0.0625"));
            logCommands = Boolean.parseBoolean(values.getOrDefault("commands.log", "true"));
            silentCommandBlocks = Boolean.parseBoolean(values.get("commands.silent-commandblock-console"));
            spamExclusions = new java.util.ArrayList<>(java.util.Arrays.stream(values.getOrDefault("commands.spam-exclusions", "/skill").split(","))
                    .map(String::strip).filter(s -> !s.isEmpty()).toList());
            disablePlayerDataSaving = Boolean.parseBoolean(values.get("players.disable-saving"));
            disableStatSaving = Boolean.parseBoolean(values.get("stats.disable-saving"));
            disableAdvancementSaving = Boolean.parseBoolean(values.get("advancements.disable-saving"));
            playerSample = Integer.parseInt(values.getOrDefault("sample-count", "12"));
            logVillagerDeaths = Boolean.parseBoolean(values.getOrDefault("log-villager-deaths", "true"));
            logNamedDeaths = Boolean.parseBoolean(values.getOrDefault("log-named-deaths", "true"));
        }
    }

    private SpigotConfig() {}
}
