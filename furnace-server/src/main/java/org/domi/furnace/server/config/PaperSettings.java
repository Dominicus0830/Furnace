// Paper·Spigot·Bukkit 설정 파일에 있던 것 가운데 서버 전체에 한 벌인 값(furnace.properties). 키 이름은 원래 이름을 따르고, 기본값은 Paper 1.20.1 이다.
// 월드·종류마다 다른 게임 규칙 값은 여기 넣지 않는다(server/config/game).
package org.domi.furnace.server.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.text.serializer.LegacyTextSerializer;
import org.domi.furnace.server.attribute.Attribute;
import org.domi.furnace.server.i18n.Lang;

/**
 * whitelistMessage·serverFullMessage·unknownCommandMessage: spigot.yml messages.* (& 색 코드). 비우면 바닐라 번역 문구(클라이언트 언어).
 * outdatedClientMessage·outdatedServerMessage: {0} 자리에 서버 버전. shutdownMessage: bukkit.yml settings.shutdown-message.
 * allowEnd: bukkit.yml settings.allow-end. false 면 엔드 차원을 켜지 않는다.
 * max*: spigot.yml settings.attribute.*.max — 명령·플러그인·저장 파일이 올릴 수 있는 속성 상한.
 * disable*Updates: paper-global.yml block-updates.* — 켜면 그 블록이 이웃에 반응해 모양을 바꾸지 않는다(리소스 팩 블록 플러그인용).
 * allowPistonDuplication: paper-global.yml unsupported-settings. 끄면(Paper 기본) 피스톤이 옮길 블록을 옮기는 순간의 상태로 읽는다(TNT·카펫·레일 복제 막기).
 * fixCureDiscount: 좀비 주민을 다시 치료해도 치료 평판이 쌓이지 않는다. phantoms*·insomniaStartTicks: paper-world-defaults.yml entities.behavior.*.
 * resolveBookSelectors: paper-global.yml item-validation. 끄면 책의 선택자·점수 글을 풀지 않는다.
 * movedTooQuicklyMultiplier·movedWronglyThreshold: spigot.yml settings.moved-*.
 * disable*Saving: spigot.yml players·stats·advancements.disable-saving. 켜면 그 파일을 쓰지 않는다(읽기는 그대로).
 * maxJoinsPerTick: paper-global.yml misc. 50ms 마다 이 수만 게임 단계로 들인다(0 = 제한 없음). sampleCount: 서버 목록에 보이는 이름 수.
 * logCommands·spamExclusions(쉼표로 나눈 글머리)·silentCommandBlockConsole: spigot.yml commands.*. log*Deaths: 주민·이름 붙은 개체의 죽음을 콘솔에 남긴다.
 */
public record PaperSettings(String whitelistMessage, String serverFullMessage, String unknownCommandMessage,
                            String outdatedClientMessage, String outdatedServerMessage, String shutdownMessage, boolean allowEnd,
                            double maxHealth, double maxMovementSpeed, double maxAttackDamage,
                            boolean disableNoteblockUpdates, boolean disableTripwireUpdates, boolean disableChorusPlantUpdates,
                            boolean disableMushroomBlockUpdates, boolean allowPistonDuplication, boolean fixCureDiscount,
                            boolean phantomsSkipCreative, boolean phantomsOnlyInsomniacs, int insomniaStartTicks,
                            boolean resolveBookSelectors, double movedTooQuicklyMultiplier, double movedWronglyThreshold,
                            boolean disablePlayerSaving, boolean disableStatSaving, boolean disableAdvancementSaving,
                            int maxJoinsPerTick, int sampleCount, boolean logCommands, String spamExclusions,
                            boolean silentCommandBlockConsole, boolean logVillagerDeaths, boolean logNamedDeaths,
                            String authServersDownMessage,
                            String throttleMessage,
                            String flyingPlayerMessage,
                            String flyingVehicleMessage,
                            String noPermissionMessage,
                            boolean displayNameInQuit,
                            boolean timeAllWorlds,
                            boolean suggestPlayersOnNull,
                            boolean usernameValidation,
                            int compressionLevel,
                            int nettyThreads,
                            boolean warnOnOverload,
                            boolean queryPlugins,
                            int playerSaveRate,
                            boolean consoleAllPermissions,
                            int userCacheSize,
                            boolean userCacheOnStopOnly,
                            String forcedStats,
                            boolean alternativeLuck,
                            String minimumApi,
                            boolean tabComplete,
                            String disabledAdvancements,
                            String tooManyPacketsMessage) {

    public static final String WHITELIST = "messages.whitelist", SERVER_FULL = "messages.server-full",
            UNKNOWN_COMMAND = "messages.unknown-command", OUTDATED_CLIENT = "messages.outdated-client",
            OUTDATED_SERVER = "messages.outdated-server", SHUTDOWN = "shutdown-message", ALLOW_END = "allow-end",
            MAX_HEALTH = "attribute.max-health.max", MAX_MOVEMENT_SPEED = "attribute.movement-speed.max",
            MAX_ATTACK_DAMAGE = "attribute.attack-damage.max",
            NOTEBLOCK = "block-updates.disable-noteblock-updates", TRIPWIRE = "block-updates.disable-tripwire-updates",
            CHORUS = "block-updates.disable-chorus-plant-updates", MUSHROOM = "block-updates.disable-mushroom-block-updates",
            PISTON_DUPE = "unsupported-settings.allow-piston-duplication",
            CURE_DISCOUNT = "fixes.fix-curing-zombie-villager-discount-exploit",
            PHANTOM_CREATIVE = "entities.behavior.phantoms-do-not-spawn-on-creative-players",
            PHANTOM_INSOMNIA = "entities.behavior.phantoms-only-attack-insomniacs",
            INSOMNIA_TICKS = "entities.behavior.player-insomnia-start-ticks",
            BOOK_SELECTORS = "item-validation.resolve-selectors-in-books",
            MOVED_TOO_QUICKLY = "moved-too-quickly-multiplier", MOVED_WRONGLY = "moved-wrongly-threshold",
            PLAYER_SAVING = "players.disable-saving", STAT_SAVING = "stats.disable-saving",
            ADVANCEMENT_SAVING = "advancements.disable-saving", MAX_JOINS = "misc.max-joins-per-tick", SAMPLE_COUNT = "sample-count",
            LOG_COMMANDS = "commands.log", SPAM_EXCLUSIONS = "commands.spam-exclusions",
            SILENT_COMMAND_BLOCKS = "commands.silent-commandblock-console",
            LOG_VILLAGER_DEATHS = "log-villager-deaths", LOG_NAMED_DEATHS = "log-named-deaths",
            AUTH_DOWN = "messages.kick.authentication-servers-down",
            THROTTLED = "messages.kick.connection-throttle",
            FLYING = "messages.kick.flying-player",
            FLYING_RIDE = "messages.kick.flying-vehicle",
            NO_PERMISSION = "messages.no-permission",
            QUIT_DISPLAY_NAME = "messages.use-display-name-in-quit-message",
            TIME_ALL_WORLDS = "commands.time-command-affects-all-worlds",
            SUGGEST_NAMES = "commands.suggest-player-names-when-null-tab-completions",
            NAME_CHECK = "unsupported-settings.perform-username-validation",
            COMPRESSION_LEVEL = "misc.compression-level",
            NETTY_THREADS = "netty-threads",
            WARN_OVERLOAD = "warn-on-overload",
            QUERY_PLUGINS = "query.plugins",
            PLAYER_SAVE_RATE = "player-auto-save.rate",
            CONSOLE_ALL = "console.has-all-permissions",
            USER_CACHE_SIZE = "user-cache-size",
            USER_CACHE_ON_STOP = "save-user-cache-on-stop-only",
            FORCED_STATS = "stats.forced-stats",
            ALT_LUCK = "misc.use-alternative-luck-formula",
            MINIMUM_API = "minimum-api",
            TAB_COMPLETE = "commands.tab-complete",
            DISABLED_ADVANCEMENTS = "advancements.disabled",
            TOO_MANY_PACKETS = "messages.kick.too-many-packets";

    /** 숫자 값(속성 상한·이동 검사)으로 받는 가장 큰 값. */
    private static final double LIMIT = 1.0e9;

    public static final PaperSettings DEFAULT = new PaperSettings("You are not whitelisted on this server!", "The server is full!",
            "Unknown command. Type \"/help\" for help.", "Outdated client! Please use {0}", "Outdated server! I'm still on {0}",
            "Server closed", true, 2048, 2048, 2048, false, false, false, false,
            false, true, true, true, 72000, false, 10.0, 0.0625,
            false, false, false, 5, 12, true, "/skill", false, true, true,
            "", "", "", "", "", true, false, true, true, -1, 0, true, true, -1, false, 1000, false, "", false, "none",
            true, "",
            "");

    private static volatile PaperSettings current = DEFAULT;

    public static PaperSettings current() { return current; }

    /** null 이면 설치하기 전으로(값은 DEFAULT, 속성 상한은 바닐라) — 시험이 되돌릴 때 쓴다. */
    public static void install(PaperSettings s) {
        current = s == null ? DEFAULT : s;
        Attribute.MAX_HEALTH.configureMax(s == null ? 0 : s.maxHealth);
        Attribute.MOVEMENT_SPEED.configureMax(s == null ? 0 : s.maxMovementSpeed);
        Attribute.ATTACK_DAMAGE.configureMax(s == null ? 0 : s.maxAttackDamage);
    }

    /** 설정 문구(& 색 코드, \\n 은 줄바꿈)를 Text 로. 비었으면 vanilla 를 쓴다. */
    public static Text message(String raw, Text vanilla) {
        if (raw.isEmpty()) return vanilla;
        StringBuilder s = new StringBuilder(raw.replace("\\n", "\n"));
        for (int i = 0; i + 1 < s.length(); i++) {   // Bukkit translateAlternateColorCodes('&')
            if (s.charAt(i) == '&' && "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx".indexOf(s.charAt(i + 1)) >= 0) {
                s.setCharAt(i, '\u00a7');
                s.setCharAt(i + 1, Character.toLowerCase(s.charAt(i + 1)));
            }
        }
        return LegacyTextSerializer.section().deserialize(s.toString());
    }

    /** Paper: 너무 빠른 이동으로 보는 거리²(속도² 를 뺀 값). base = 바닐라 한도, packets = 이번 틱 이동 패킷 수, speed = 걷기·날기 속도. */
    public double movedTooQuicklyLimit(double base, int packets, double speed) {
        double s = movedTooQuicklyMultiplier * packets * speed;
        return Math.max(base, s * s);
    }

    /** 도배 셈에서 빼는 글머리 목록. */
    public java.util.List<String> spamExclusionList() {
        return java.util.Arrays.stream(spamExclusions.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    public Text whitelistText() {
        return message(whitelistMessage, Text.translatable("multiplayer.disconnect.not_whitelisted"));
    }

    public Text serverFullText() {
        return message(serverFullMessage, Text.translatable("multiplayer.disconnect.server_full"));
    }

    public Text shutdownText() {
        return message(shutdownMessage, Text.translatable("multiplayer.disconnect.server_shutdown"));
    }

    /** 다른 판의 접속을 거절하는 문구. 바닐라는 1.17 보다 옛 클라이언트에 outdated_client, 그 밖에 incompatible. */
    public Text outdatedText(int clientProtocol, int serverProtocol, String version) {
        String raw = clientProtocol < serverProtocol ? outdatedClientMessage : outdatedServerMessage;
        if (raw.isEmpty()) {
            return Text.translatable(clientProtocol < 754 ? "multiplayer.disconnect.outdated_client" : "multiplayer.disconnect.incompatible", version);
        }
        return message(raw.replace("{0}", version), Text.empty());
    }

    /** 키 → 글자(furnace.properties 에 적는 모양). {@link #from} 에 다시 넣으면 같은 값이 된다. */
    public java.util.Map<String, String> values() {
        java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put(WHITELIST, whitelistMessage);
        m.put(SERVER_FULL, serverFullMessage);
        m.put(UNKNOWN_COMMAND, unknownCommandMessage);
        m.put(OUTDATED_CLIENT, outdatedClientMessage);
        m.put(OUTDATED_SERVER, outdatedServerMessage);
        m.put(SHUTDOWN, shutdownMessage);
        m.put(ALLOW_END, String.valueOf(allowEnd));
        m.put(MAX_HEALTH, String.valueOf(maxHealth));
        m.put(MAX_MOVEMENT_SPEED, String.valueOf(maxMovementSpeed));
        m.put(MAX_ATTACK_DAMAGE, String.valueOf(maxAttackDamage));
        m.put(NOTEBLOCK, String.valueOf(disableNoteblockUpdates));
        m.put(TRIPWIRE, String.valueOf(disableTripwireUpdates));
        m.put(CHORUS, String.valueOf(disableChorusPlantUpdates));
        m.put(MUSHROOM, String.valueOf(disableMushroomBlockUpdates));
        m.put(PISTON_DUPE, String.valueOf(allowPistonDuplication));
        m.put(CURE_DISCOUNT, String.valueOf(fixCureDiscount));
        m.put(PHANTOM_CREATIVE, String.valueOf(phantomsSkipCreative));
        m.put(PHANTOM_INSOMNIA, String.valueOf(phantomsOnlyInsomniacs));
        m.put(INSOMNIA_TICKS, String.valueOf(insomniaStartTicks));
        m.put(BOOK_SELECTORS, String.valueOf(resolveBookSelectors));
        m.put(MOVED_TOO_QUICKLY, String.valueOf(movedTooQuicklyMultiplier));
        m.put(MOVED_WRONGLY, String.valueOf(movedWronglyThreshold));
        m.put(PLAYER_SAVING, String.valueOf(disablePlayerSaving));
        m.put(STAT_SAVING, String.valueOf(disableStatSaving));
        m.put(ADVANCEMENT_SAVING, String.valueOf(disableAdvancementSaving));
        m.put(MAX_JOINS, String.valueOf(maxJoinsPerTick));
        m.put(SAMPLE_COUNT, String.valueOf(sampleCount));
        m.put(LOG_COMMANDS, String.valueOf(logCommands));
        m.put(SPAM_EXCLUSIONS, spamExclusions);
        m.put(SILENT_COMMAND_BLOCKS, String.valueOf(silentCommandBlockConsole));
        m.put(LOG_VILLAGER_DEATHS, String.valueOf(logVillagerDeaths));
        m.put(LOG_NAMED_DEATHS, String.valueOf(logNamedDeaths));
        m.put(AUTH_DOWN, authServersDownMessage);
        m.put(THROTTLED, throttleMessage);
        m.put(FLYING, flyingPlayerMessage);
        m.put(FLYING_RIDE, flyingVehicleMessage);
        m.put(NO_PERMISSION, noPermissionMessage);
        m.put(QUIT_DISPLAY_NAME, String.valueOf(displayNameInQuit));
        m.put(TIME_ALL_WORLDS, String.valueOf(timeAllWorlds));
        m.put(SUGGEST_NAMES, String.valueOf(suggestPlayersOnNull));
        m.put(NAME_CHECK, String.valueOf(usernameValidation));
        m.put(COMPRESSION_LEVEL, String.valueOf(compressionLevel));
        m.put(NETTY_THREADS, String.valueOf(nettyThreads));
        m.put(WARN_OVERLOAD, String.valueOf(warnOnOverload));
        m.put(QUERY_PLUGINS, String.valueOf(queryPlugins));
        m.put(PLAYER_SAVE_RATE, String.valueOf(playerSaveRate));
        m.put(CONSOLE_ALL, String.valueOf(consoleAllPermissions));
        m.put(USER_CACHE_SIZE, String.valueOf(userCacheSize));
        m.put(USER_CACHE_ON_STOP, String.valueOf(userCacheOnStopOnly));
        m.put(FORCED_STATS, forcedStats);
        m.put(ALT_LUCK, String.valueOf(alternativeLuck));
        m.put(MINIMUM_API, minimumApi);
        m.put(TAB_COMPLETE, String.valueOf(tabComplete));
        m.put(DISABLED_ADVANCEMENTS, disabledAdvancements);
        m.put(TOO_MANY_PACKETS, tooManyPacketsMessage);
        return java.util.Collections.unmodifiableMap(m);
    }

    /** 값 하나만 바꿔 다시 끼운다(파일은 그대로). 모르는 키·잘못된 값은 IllegalArgumentException. */
    public static synchronized void change(String key, String value) {
        Properties p = new Properties();
        p.putAll(current.values());
        if (!p.containsKey(key)) throw new IllegalArgumentException(key);
        p.setProperty(key, value);
        install(from(p));
    }

    public static PaperSettings load(Path file) {
        if (!Files.exists(file)) return DEFAULT;
        return from(FurnaceProps.read(file));
    }

    /** 잘못된 값(true/false 가 아님·숫자가 아님·범위 밖)은 IllegalArgumentException. */
    public static PaperSettings from(Properties p) {
        PaperSettings d = DEFAULT;
        return new PaperSettings(text(p, WHITELIST, d.whitelistMessage), text(p, SERVER_FULL, d.serverFullMessage),
                text(p, UNKNOWN_COMMAND, d.unknownCommandMessage), text(p, OUTDATED_CLIENT, d.outdatedClientMessage),
                text(p, OUTDATED_SERVER, d.outdatedServerMessage), text(p, SHUTDOWN, d.shutdownMessage),
                OptionKeys.strictBool(p, ALLOW_END, d.allowEnd),
                number(p, MAX_HEALTH, d.maxHealth, 1, LIMIT), number(p, MAX_MOVEMENT_SPEED, d.maxMovementSpeed, 1, LIMIT),
                number(p, MAX_ATTACK_DAMAGE, d.maxAttackDamage, 1, LIMIT),
                OptionKeys.strictBool(p, NOTEBLOCK, d.disableNoteblockUpdates), OptionKeys.strictBool(p, TRIPWIRE, d.disableTripwireUpdates),
                OptionKeys.strictBool(p, CHORUS, d.disableChorusPlantUpdates), OptionKeys.strictBool(p, MUSHROOM, d.disableMushroomBlockUpdates),
                OptionKeys.strictBool(p, PISTON_DUPE, d.allowPistonDuplication), OptionKeys.strictBool(p, CURE_DISCOUNT, d.fixCureDiscount),
                OptionKeys.strictBool(p, PHANTOM_CREATIVE, d.phantomsSkipCreative),
                OptionKeys.strictBool(p, PHANTOM_INSOMNIA, d.phantomsOnlyInsomniacs),
                (int) number(p, INSOMNIA_TICKS, d.insomniaStartTicks, 0, Integer.MAX_VALUE),
                OptionKeys.strictBool(p, BOOK_SELECTORS, d.resolveBookSelectors),
                number(p, MOVED_TOO_QUICKLY, d.movedTooQuicklyMultiplier, 0, LIMIT),
                number(p, MOVED_WRONGLY, d.movedWronglyThreshold, 0, LIMIT),
                OptionKeys.strictBool(p, PLAYER_SAVING, d.disablePlayerSaving), OptionKeys.strictBool(p, STAT_SAVING, d.disableStatSaving),
                OptionKeys.strictBool(p, ADVANCEMENT_SAVING, d.disableAdvancementSaving),
                (int) number(p, MAX_JOINS, d.maxJoinsPerTick, 0, LIMIT), (int) number(p, SAMPLE_COUNT, d.sampleCount, 0, LIMIT),
                OptionKeys.strictBool(p, LOG_COMMANDS, d.logCommands), text(p, SPAM_EXCLUSIONS, d.spamExclusions),
                OptionKeys.strictBool(p, SILENT_COMMAND_BLOCKS, d.silentCommandBlockConsole),
                OptionKeys.strictBool(p, LOG_VILLAGER_DEATHS, d.logVillagerDeaths),
                OptionKeys.strictBool(p, LOG_NAMED_DEATHS, d.logNamedDeaths),
                text(p, AUTH_DOWN, d.authServersDownMessage),
                text(p, THROTTLED, d.throttleMessage),
                text(p, FLYING, d.flyingPlayerMessage),
                text(p, FLYING_RIDE, d.flyingVehicleMessage),
                text(p, NO_PERMISSION, d.noPermissionMessage),
                OptionKeys.strictBool(p, QUIT_DISPLAY_NAME, d.displayNameInQuit),
                OptionKeys.strictBool(p, TIME_ALL_WORLDS, d.timeAllWorlds),
                OptionKeys.strictBool(p, SUGGEST_NAMES, d.suggestPlayersOnNull),
                OptionKeys.strictBool(p, NAME_CHECK, d.usernameValidation),
                (int) number(p, COMPRESSION_LEVEL, d.compressionLevel, -1, 9),
                (int) number(p, NETTY_THREADS, d.nettyThreads, 0, 1024),
                OptionKeys.strictBool(p, WARN_OVERLOAD, d.warnOnOverload),
                OptionKeys.strictBool(p, QUERY_PLUGINS, d.queryPlugins),
                (int) number(p, PLAYER_SAVE_RATE, d.playerSaveRate, -1, 2000000000),
                OptionKeys.strictBool(p, CONSOLE_ALL, d.consoleAllPermissions),
                (int) number(p, USER_CACHE_SIZE, d.userCacheSize, 1, 1000000),
                OptionKeys.strictBool(p, USER_CACHE_ON_STOP, d.userCacheOnStopOnly),
                text(p, FORCED_STATS, d.forcedStats),
                OptionKeys.strictBool(p, ALT_LUCK, d.alternativeLuck),
                text(p, MINIMUM_API, d.minimumApi),
                OptionKeys.strictBool(p, TAB_COMPLETE, d.tabComplete),
                text(p, DISABLED_ADVANCEMENTS, d.disabledAdvancements),
                text(p, TOO_MANY_PACKETS, d.tooManyPacketsMessage));
    }

    private static String text(Properties p, String key, String def) {
        String v = p.getProperty(key);
        return v == null ? def : v.strip();
    }

    private static double number(Properties p, String key, double def, double min, double max) {
        String v = p.getProperty(key);
        if (v == null) return def;
        double n;
        try {
            n = Double.parseDouble(v.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(Lang.t("cfg.not-number", key, v), e);
        }
        if (!(n >= min && n <= max)) throw new IllegalArgumentException(Lang.t("cfg.out-of-range", key, v, (long) min, (long) max));
        return n;
    }
}
