// furnace.properties 자동 생성: 없으면 모든 옵션을 기본값·설명과 함께 쓰고, 있으면 빠진 옵션만 끝에 덧붙인다(바닐라 server.properties 처럼).
// 서버 언어를 바꾸면 Furnace 가 쓴 설명 주석만 그 언어로 바뀐다. 사용자가 적은 값·주석·순서는 건드리지 않는다. 기본값 그대로 쓰므로 파일이 생겨도 서버 동작은 바뀌지 않는다.
package org.domi.furnace.server.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.ConnectionLimits;
import org.domi.furnace.server.net.protocol.ConnectionState;

public final class FurnacePropertiesFile {

    private FurnacePropertiesFile() {}

    /**
     * 옵션 한 줄. commented 면 "#key=value" 로 쓴다 — 비워 두는 것과 적는 것이 뜻이 다르거나(신뢰 목록·차원 시드),
     * 기본값이 기계마다 달라(코어 수) 고정하면 안 되는 옵션.
     */
    record Option(String key, String value, boolean commented, Text help) {}

    record Section(Text title, List<Option> options) {}

    /** 언어 코드를 주면 그 언어의 글. */
    interface Text {
        String in(String lang);
    }

    private static Text text(String key, Object... args) { return lang -> oneLine(Lang.in(lang, key, args)); }

    /** 주석 한 줄은 한 줄이어야 한다(번역에 줄바꿈이 들어가면 다음 줄이 설정으로 읽힌다). */
    private static String oneLine(String s) { return s.replaceAll("\\R", " "); }

    public enum Result { CREATED, APPENDED, TRANSLATED, UNCHANGED }

    // helpKey 는 furnace-lang 의 키(cfg.help.…) — 파일에 쓰는 때의 서버 언어로 풀어 쓴다.
    private static Option opt(String key, Object value, String helpKey) { return new Option(key, String.valueOf(value), false, text(helpKey)); }

    private static Option commented(String key, Object value, String helpKey) { return new Option(key, String.valueOf(value), true, text(helpKey)); }

    private static Option optText(String key, Object value, Text help) { return new Option(key, String.valueOf(value), false, help); }

    /** 모든 옵션(섹션 순서대로). 새 키는 OptionKeys 키 표와 여기 둘 다에 넣는다 — FurnacePropertiesFileTest 가 빠진 키를 잡는다. */
    static List<Section> sections() {
        Config d = Config.DEFAULT;
        OperatorOptions o = OperatorOptions.DEFAULT;
        List<Section> s = new ArrayList<>();
        s.add(new Section(text("cfg.section.chunks-world"), List.of(
                opt("chunks-per-tick", "auto",
                        "cfg.help.chunks-per-tick"),
                opt("spawn-chunk-radius", d.spawnChunkRadius(), "cfg.help.spawn-chunk-radius"),
                opt("io-threads", d.ioThreads(), "cfg.help.io-threads"),
                opt("gen-threads", 0, "cfg.help.gen-threads"),
                opt("chunk-threads", 0, "cfg.help.chunk-threads"),
                opt("autosave-ticks", d.autosaveTicks(), "cfg.help.autosave-ticks"),
                opt("chunk-eviction-grace-ticks", d.chunkEvictionGraceTicks(), "cfg.help.chunk-eviction-grace-ticks"),
                commented("entity-view-distance", "", "cfg.help.entity-view-distance"),
                opt("worlds.autoload", "", "cfg.help.worlds.autoload"),
                commented("view-distance.default", "", "cfg.help.view-distance.default"),
                commented("simulation-distance.default", "", "cfg.help.simulation-distance.default"),
                commented("dimension-seed.the_nether", "", "cfg.help.dimension-seed.the_nether"),
                commented("dimension-seed.the_end", "", "cfg.help.dimension-seed.the_end"),
                commented("worldgen-hooks.overworld", "", "cfg.help.worldgen-hooks.overworld"),
                commented("worldgen-hooks.the_nether", "", "cfg.help.worldgen-hooks.the_nether"),
                commented("worldgen-hooks.the_end", "", "cfg.help.worldgen-hooks.the_end"),
                commented("world-storage.overworld", "", "cfg.help.world-storage.overworld"),
                commented("world-storage.the_nether", "", "cfg.help.world-storage.the_nether"),
                commented("world-storage.the_end", "", "cfg.help.world-storage.the_end"),
                commented("player-storage", "", "cfg.help.player-storage"),
                commented("world-generator.overworld", "", "cfg.help.world-generator.overworld"),
                commented("world-generator.the_nether", "", "cfg.help.world-generator.the_nether"),
                commented("world-generator.the_end", "", "cfg.help.world-generator.the_end"),
                commented("world-biome-provider.overworld", "", "cfg.help.world-biome-provider.overworld"),
                commented("world-biome-provider.the_nether", "", "cfg.help.world-biome-provider.the_nether"),
                commented("world-biome-provider.the_end", "", "cfg.help.world-biome-provider.the_end"),
                opt(WorldgenGuardSettings.KEY, WorldgenGuardSettings.DEFAULT.tickGuard(),
                        "cfg.help.worldgen.tick-guard"),
                opt("enchantments.disabled", "", "cfg.help.enchantments.disabled")
        )));
        s.add(new Section(text("cfg.section.ticks-regions"), List.of(
                opt("tick-nanos", d.tickNanos(), "cfg.help.tick-nanos"),
                commented("region-threads", "", "cfg.help.region-threads"),
                opt("shared-region-pool", RegionPoolSettings.DEFAULT.shared(), "cfg.help.shared-region-pool"),
                opt("region-pool-dim-cap", RegionPoolSettings.DEFAULT.dimCap(), "cfg.help.region-pool-dim-cap"),
                opt("region-pool-starve-ticks", RegionPoolSettings.DEFAULT.starveTicks(), "cfg.help.region-pool-starve-ticks"),
                opt("region-section-shift", d.regionSectionShift(), "cfg.help.region-section-shift"),
                opt("region-merge-radius", d.regionMergeRadius(), "cfg.help.region-merge-radius"),
                opt("light.async", LightSettings.DEFAULT.async(), "cfg.help.light.async"),
                opt("light.async-threads", LightSettings.DEFAULT.threads(), "cfg.help.light.async-threads")
        )));
        {   // 엔티티 활성 범위(D11) — 키 이름은 Spigot spigot.yml 과 같다
            EntityActivationSettings ear = EntityActivationSettings.DEFAULT;
            List<Option> l = new ArrayList<>();
            l.add(opt(EntityActivationSettings.PREFIX + "enabled", ear.enabled(),
                    "cfg.help.entity-activation-range.enabled"));
            for (String[] k : EntityActivationSettings.INT_KEYS) l.add(optText(EntityActivationSettings.PREFIX + k[0], k[1], text(k[2])));
            for (String[] k : EntityActivationSettings.BOOL_KEYS) l.add(optText(EntityActivationSettings.PREFIX + k[0], k[1], text(k[2])));
            s.add(new Section(text("cfg.section.entity-activation"), l));
        }
        {   // 엔티티 손잡이(T-122) — 키 이름은 spigot.yml·paper-world-defaults.yml 과 같다
            EntityHandleSettings h = EntityHandleSettings.DEFAULT;
            List<Option> l = new ArrayList<>();
            l.add(opt(EntityHandleSettings.ITEM_MERGE, h.itemMerge(),
                    "cfg.help.merge-radius.item"));
            l.add(opt(EntityHandleSettings.EXP_MERGE, (int) h.expMerge(),
                    "cfg.help.merge-radius.exp"));
            l.add(opt(EntityHandleSettings.MAX_COLLISIONS, h.maxEntityCollisions(),
                    "cfg.help.collisions.max-entity-collisions"));
            l.add(opt(EntityHandleSettings.TRACKING + "enabled", h.trackingEnabled(),
                    "cfg.help.entity-tracking-range.enabled"));
            for (String[] k : EntityHandleSettings.TRACKING_KEYS) {
                l.add(optText(EntityHandleSettings.TRACKING + k[0], k[1], lang -> oneLine(Lang.in(lang, "cfg.help.tracking-line", Lang.in(lang, k[2])))));
            }
            l.add(opt(EntityHandleSettings.ITEM_MERGE_INTO_TICKING, h.itemMergeIntoTicking(),
                    "cfg.help.item-merge.always-into-ticking"));
            l.add(opt(EntityHandleSettings.SKIP_UNPUSHABLE, h.skipUnpushableCollisions(),
                    "cfg.help.collisions.skip-unpushable"));
            l.add(opt(EntityHandleSettings.PLAYER_CRAMMING, h.allowPlayerCrammingDamage(),
                    "cfg.help.collisions.allow-player-cramming-damage"));
            l.add(opt(EntityHandleSettings.WINDOW_HEAL, h.invulnerableWindowHeal(), "cfg.help.damage.invulnerable-window-heal"));
            s.add(new Section(text("cfg.section.entity-handles"), l));
        }
        {   // 전리품 상자 다시 채우기 — 키 이름은 Paper paper-world-defaults.yml lootables.* 와 같다
            List<Option> l = new ArrayList<>();
            for (String[] k : LootableSettings.KEYS) l.add(optText(LootableSettings.PREFIX + k[0], k[2], text(k[3])));
            s.add(new Section(text("cfg.section.lootables"), l));
        }
        s.add(new Section(text("cfg.section.chat-ops"), List.of(
                opt("chat.strict-order", o.strictChatOrder(), "cfg.help.chat.strict-order"),
                opt("chat.unsigned-as-system", o.unsignedChatAsSystem(), "cfg.help.chat.unsigned-as-system"),
                opt("server-brand", o.serverBrand(), "cfg.help.server-brand"),
                opt("commands.send-namespaced", o.sendNamespacedCommands(), "cfg.help.commands.send-namespaced"),
                opt("commands.region-drain", o.commandRegionDrain(), "cfg.help.commands.region-drain"),
                opt("announce-sleep-status", o.announceSleepStatus(), "cfg.help.announce-sleep-status"),
                opt("world.tick-when-empty", o.tickWhenEmpty(), "cfg.help.world.tick-when-empty"),
                opt("gravity-block-portal-dupe", o.gravityBlockPortalDupe(), "cfg.help.gravity-block-portal-dupe"),
                opt("explosion.paper-rules", o.paperExplosionRules(), "cfg.help.explosion.paper-rules"),
                opt("motd-format", o.motdFormat(), "cfg.help.motd-format"),
                opt("confirm-interrupt", o.confirmInterrupt(), "cfg.help.confirm-interrupt"),
                opt("confirm-interrupt-seconds", o.interruptConfirmSeconds(), "cfg.help.confirm-interrupt-seconds")
        )));
        PaperSettings ps = PaperSettings.DEFAULT;
        s.add(new Section(text("cfg.section.paper"), List.of(
                opt(PaperSettings.WHITELIST, ps.whitelistMessage(), "cfg.help.messages.whitelist"),
                opt(PaperSettings.SERVER_FULL, ps.serverFullMessage(), "cfg.help.messages.server-full"),
                opt(PaperSettings.UNKNOWN_COMMAND, ps.unknownCommandMessage(), "cfg.help.messages.unknown-command"),
                opt(PaperSettings.OUTDATED_CLIENT, ps.outdatedClientMessage(), "cfg.help.messages.outdated-client"),
                opt(PaperSettings.OUTDATED_SERVER, ps.outdatedServerMessage(), "cfg.help.messages.outdated-server"),
                opt(PaperSettings.SHUTDOWN, ps.shutdownMessage(), "cfg.help.shutdown-message"),
                opt(PaperSettings.ALLOW_END, ps.allowEnd(), "cfg.help.allow-end"),
                opt(PaperSettings.MAX_HEALTH, (int) ps.maxHealth(), "cfg.help.attribute.max-health.max"),
                opt(PaperSettings.MAX_MOVEMENT_SPEED, (int) ps.maxMovementSpeed(), "cfg.help.attribute.movement-speed.max"),
                opt(PaperSettings.MAX_ATTACK_DAMAGE, (int) ps.maxAttackDamage(), "cfg.help.attribute.attack-damage.max"),
                opt(PaperSettings.NOTEBLOCK, ps.disableNoteblockUpdates(), "cfg.help.block-updates.disable-noteblock-updates"),
                opt(PaperSettings.TRIPWIRE, ps.disableTripwireUpdates(), "cfg.help.block-updates.disable-tripwire-updates"),
                opt(PaperSettings.CHORUS, ps.disableChorusPlantUpdates(), "cfg.help.block-updates.disable-chorus-plant-updates"),
                opt(PaperSettings.MUSHROOM, ps.disableMushroomBlockUpdates(), "cfg.help.block-updates.disable-mushroom-block-updates"),
                opt(PaperSettings.PISTON_DUPE, ps.allowPistonDuplication(), "cfg.help.unsupported-settings.allow-piston-duplication"),
                opt(PaperSettings.PHANTOM_CREATIVE, ps.phantomsSkipCreative(), "cfg.help.entities.behavior.phantoms-do-not-spawn-on-creative-players"),
                opt(PaperSettings.PHANTOM_INSOMNIA, ps.phantomsOnlyInsomniacs(), "cfg.help.entities.behavior.phantoms-only-attack-insomniacs"),
                opt(PaperSettings.INSOMNIA_TICKS, ps.insomniaStartTicks(), "cfg.help.entities.behavior.player-insomnia-start-ticks"),
                opt(PaperSettings.BOOK_SELECTORS, ps.resolveBookSelectors(), "cfg.help.item-validation.resolve-selectors-in-books"),
                opt(PaperSettings.MOVED_TOO_QUICKLY, (int) ps.movedTooQuicklyMultiplier(), "cfg.help.moved-too-quickly-multiplier"),
                opt(PaperSettings.MOVED_WRONGLY, ps.movedWronglyThreshold(), "cfg.help.moved-wrongly-threshold"),
                opt(PaperSettings.PLAYER_SAVING, ps.disablePlayerSaving(), "cfg.help.players.disable-saving"),
                opt(PaperSettings.STAT_SAVING, ps.disableStatSaving(), "cfg.help.stats.disable-saving"),
                opt(PaperSettings.ADVANCEMENT_SAVING, ps.disableAdvancementSaving(), "cfg.help.advancements.disable-saving"),
                opt(PaperSettings.MAX_JOINS, ps.maxJoinsPerTick(), "cfg.help.misc.max-joins-per-tick"),
                opt(PaperSettings.SAMPLE_COUNT, ps.sampleCount(), "cfg.help.sample-count"),
                opt(PaperSettings.LOG_COMMANDS, ps.logCommands(), "cfg.help.commands.log"),
                opt(PaperSettings.SPAM_EXCLUSIONS, ps.spamExclusions(), "cfg.help.commands.spam-exclusions"),
                opt(PaperSettings.SILENT_COMMAND_BLOCKS, ps.silentCommandBlockConsole(), "cfg.help.commands.silent-commandblock-console"),
                opt(PaperSettings.LOG_VILLAGER_DEATHS, ps.logVillagerDeaths(), "cfg.help.log-villager-deaths"),
                opt(PaperSettings.LOG_NAMED_DEATHS, ps.logNamedDeaths(), "cfg.help.log-named-deaths"),
                opt(PaperSettings.AUTH_DOWN, ps.authServersDownMessage(), "cfg.help.messages.kick.authentication-servers-down"),
                opt(PaperSettings.THROTTLED, ps.throttleMessage(), "cfg.help.messages.kick.connection-throttle"),
                opt(PaperSettings.FLYING, ps.flyingPlayerMessage(), "cfg.help.messages.kick.flying-player"),
                opt(PaperSettings.FLYING_RIDE, ps.flyingVehicleMessage(), "cfg.help.messages.kick.flying-vehicle"),
                opt(PaperSettings.NO_PERMISSION, ps.noPermissionMessage(), "cfg.help.messages.no-permission"),
                opt(PaperSettings.QUIT_DISPLAY_NAME, ps.displayNameInQuit(), "cfg.help.messages.use-display-name-in-quit-message"),
                opt(PaperSettings.TIME_ALL_WORLDS, ps.timeAllWorlds(), "cfg.help.commands.time-command-affects-all-worlds"),
                opt(PaperSettings.SUGGEST_NAMES, ps.suggestPlayersOnNull(), "cfg.help.commands.suggest-player-names-when-null-tab-completions"),
                opt(PaperSettings.NAME_CHECK, ps.usernameValidation(), "cfg.help.unsupported-settings.perform-username-validation"),
                opt(PaperSettings.COMPRESSION_LEVEL, ps.compressionLevel(), "cfg.help.misc.compression-level"),
                opt(PaperSettings.NETTY_THREADS, ps.nettyThreads(), "cfg.help.netty-threads"),
                opt(PaperSettings.WARN_OVERLOAD, ps.warnOnOverload(), "cfg.help.warn-on-overload"),
                opt(PaperSettings.QUERY_PLUGINS, ps.queryPlugins(), "cfg.help.query.plugins"),
                opt(PaperSettings.PLAYER_SAVE_RATE, ps.playerSaveRate(), "cfg.help.player-auto-save.rate"),
                opt(PaperSettings.CONSOLE_ALL, ps.consoleAllPermissions(), "cfg.help.console.has-all-permissions"),
                opt(PaperSettings.USER_CACHE_SIZE, ps.userCacheSize(), "cfg.help.user-cache-size"),
                opt(PaperSettings.USER_CACHE_ON_STOP, ps.userCacheOnStopOnly(), "cfg.help.save-user-cache-on-stop-only"),
                opt(PaperSettings.FORCED_STATS, ps.forcedStats(), "cfg.help.stats.forced-stats"),
                opt(PaperSettings.ALT_LUCK, ps.alternativeLuck(), "cfg.help.misc.use-alternative-luck-formula"),
                opt(PaperSettings.MINIMUM_API, ps.minimumApi(), "cfg.help.minimum-api"),
                opt(PaperSettings.TAB_COMPLETE, ps.tabComplete(), "cfg.help.commands.tab-complete"),
                opt(PaperSettings.DISABLED_ADVANCEMENTS, ps.disabledAdvancements(), "cfg.help.advancements.disabled"),
                opt(PaperSettings.TOO_MANY_PACKETS, ps.tooManyPacketsMessage(), "cfg.help.messages.kick.too-many-packets")
        )));
        s.add(new Section(text("cfg.section.proxy"), List.of(
                opt("velocity-secret", d.velocitySecret(), "cfg.help.velocity-secret"),
                opt("bungeecord", d.bungeecord(), "cfg.help.bungeecord"),
                commented("proxy-required-message", "", "cfg.help.proxy-required-message"),
                opt("hide-hashed-seed", false, "cfg.help.hide-hashed-seed"),
                opt("proxy-protocol", ConnectionLimits.DEFAULT.proxyProtocol(), "cfg.help.proxy-protocol"),
                commented("proxy-protocol.trusted", "", "cfg.help.proxy-protocol.trusted")
        )));
        s.add(new Section(text("cfg.section.connection"), connectionOptions()));
        s.add(new Section(text("cfg.section.network"), List.of(
                opt("io-uring", org.domi.furnace.server.net.TransportOptions.DEFAULT.ioUring(), "cfg.help.io-uring")
        )));
        var rcon = org.domi.furnace.server.remote.RconLimits.DEFAULT;
        s.add(new Section(text("cfg.section.rcon"), List.of(
                opt("rcon.max-clients", rcon.maxClients(), "cfg.help.rcon.max-clients"),
                opt("rcon.max-clients-per-ip", rcon.maxClientsPerIp(), "cfg.help.rcon.max-clients-per-ip"),
                opt("rcon.max-fails-per-connection", rcon.maxFailsPerConnection(), "cfg.help.rcon.max-fails-per-connection"),
                opt("rcon.max-fails-per-ip", rcon.maxFailsPerIp(), "cfg.help.rcon.max-fails-per-ip")
        )));
        var m = org.domi.furnace.server.metrics.MetricsOptions.DEFAULT;
        s.add(new Section(text("cfg.section.metrics"), List.of(
                opt("metrics.prometheus.enabled", m.prometheus(), "cfg.help.metrics.prometheus.enabled"),
                opt("metrics.prometheus.bind", m.bind(), "cfg.help.metrics.prometheus.bind"),
                opt("metrics.prometheus.port", m.port(), "cfg.help.metrics.prometheus.port"),
                opt("metrics.prometheus.token", m.token(), "cfg.help.metrics.prometheus.token"),
                opt("metrics.jmx.enabled", m.jmx(), "cfg.help.metrics.jmx.enabled")
        )));
        var mt = org.domi.furnace.server.maintenance.MaintenanceOptions.DEFAULT;
        s.add(new Section(text("cfg.section.idle-backup"), List.of(
                opt("idle-pause.empty-seconds", mt.idlePauseSeconds(), "cfg.help.idle-pause.empty-seconds"),
                opt("idle-pause.flush-caches", mt.idlePauseFlush(), "cfg.help.idle-pause.flush-caches"),
                opt("backup.interval-minutes", mt.backupIntervalMinutes(), "cfg.help.backup.interval-minutes"),
                optText("backup.directory", "", text("cfg.help.backup.directory", mt.backupDirectory())),
                opt("backup.keep", mt.backupKeep(), "cfg.help.backup.keep"),
                opt("backup.format", mt.backupFormat().name().toLowerCase(java.util.Locale.ROOT), "cfg.help.backup.format"),
                opt("backup.compression", mt.backupCompression().name().toLowerCase(java.util.Locale.ROOT), "cfg.help.backup.compression"),
                opt("backup.skip-if-no-players", mt.backupSkipIdle(), "cfg.help.backup.skip-if-no-players"),
                opt("backup.hold-timeout-seconds", mt.backupHoldTimeoutSeconds(), "cfg.help.backup.hold-timeout-seconds")
        )));
        s.add(new Section(text("cfg.section.config-console"), List.of(
                opt("config-version", ConfigMigration.CURRENT, "cfg.help.config-version"),
                opt("config.preset", "none", "cfg.help.config.preset"),
                opt("jvm.check", true, "cfg.help.jvm.check"),
                opt("console.jline", true, "cfg.help.console.jline"),
                opt("console.history-size", org.domi.furnace.server.ConsoleInput.DEFAULT_HISTORY_SIZE, "cfg.help.console.history-size"),
                opt(org.domi.furnace.server.i18n.Lang.KEY, "auto", "cfg.help.language")
        )));
        s.add(new Section(text("cfg.section.plugins"), List.of(
                opt("plugins.fail-fast", false, "cfg.help.plugins.fail-fast"),
                opt("plugins.data-root", "", "cfg.help.plugins.data-root"),
                opt("plugins.dev-mode", false, "cfg.help.plugins.dev-mode"),
                opt("plugins.dev-mode.auto-reload", false, "cfg.help.plugins.dev-mode.auto-reload"),
                commented("plugins.log-level.<plugin-name>", "INFO", "cfg.help.plugins.log-level"),
                opt("plugins.compat.bukkit", true, "cfg.help.plugins.compat.bukkit"),
                opt("plugins.compat.nms.enabled", true, "cfg.help.plugins.compat.nms.enabled"),
                opt("plugins.compat.nms.strict", false, "cfg.help.plugins.compat.nms.strict"),
                opt("plugins.compat.nms.missing-class-log", "summary", "cfg.help.plugins.compat.nms.missing-class-log"),
                opt("plugins.compat.nms.version-package", "plain", "cfg.help.plugins.compat.nms.version-package"),
                opt("plugins.compat.nms.spigot-mappings", org.domi.furnace.server.plugin.PluginSettings.SPIGOT_MAPPINGS_DEFAULT, "cfg.help.plugins.compat.nms.spigot-mappings"),
                opt("plugins.compat.nms.spigot-mappings.files", "", "cfg.help.plugins.compat.nms.spigot-mappings.files"),
                opt("plugins.chunk-tickets.max-per-plugin", org.domi.furnace.api.world.ChunkTickets.MAX_CHUNKS_PER_OWNER, "cfg.help.plugins.chunk-tickets.max-per-plugin"),
                opt("plugins.compat.config.paper-default-separator", false, "cfg.help.plugins.compat.config.paper-default-separator"),
                opt("plugins.compat.permissions-file", "permissions.yml", "cfg.help.plugins.compat.permissions-file"),
                opt("plugins.update-folder", "update", "cfg.help.plugins.update-folder"),
                opt("plugins.compat.permissions-before-plugins", true, "cfg.help.plugins.compat.permissions-before-plugins"),
                opt("plugins.async-threads", "platform", "cfg.help.plugins.async-threads"),
                opt("plugins.compat.scheduler.async-threads", "platform", "cfg.help.plugins.compat.scheduler.async-threads"),
                opt("plugins.compat.libraries", "all", "cfg.help.plugins.compat.libraries"),
                opt("plugins.compat.libraries.mojang", true, "cfg.help.plugins.compat.libraries.mojang"),
                opt("plugins.compat.libraries.declared", true, "cfg.help.plugins.compat.libraries.declared"),
                opt("plugins.libraries.enabled", false, "cfg.help.plugins.libraries.enabled"),
                commented("plugins.libraries.offline", false, "cfg.help.plugins.libraries.offline"),
                commented("plugins.libraries.transitive", true, "cfg.help.plugins.libraries.transitive"),
                commented("plugins.libraries.require-checksum", false, "cfg.help.plugins.libraries.require-checksum"),
                opt("plugins.libraries.cache", "", "cfg.help.plugins.libraries.cache"),
                opt("plugins.libraries.timeout-seconds", 30, "cfg.help.plugins.libraries.timeout-seconds"),
                commented("plugins.libraries.max-size-mb", 256, "cfg.help.plugins.libraries.max-size-mb")
        )));
        return s;
    }

    private static List<Option> connectionOptions() {
        ConnectionLimits c = ConnectionLimits.DEFAULT;
        List<Option> l = new ArrayList<>();
        l.add(opt("connection.read-timeout-seconds", c.readTimeoutSeconds(), "cfg.help.connection.read-timeout-seconds"));
        l.add(opt("connection.throttle-millis", c.reconnectThrottle(), "cfg.help.connection.throttle-millis"));
        for (ConnectionState st : ConnectionState.values()) {
            String n = st.name().toLowerCase(java.util.Locale.ROOT);
            ConnectionLimits.StateLimits sl = c.of(st);
            l.add(optText("connection." + n + ".packets-per-second", sl.packetsPerSecond(), text("cfg.help.connection.packets-per-second", n)));
            l.add(optText("connection." + n + ".packets-burst", sl.packetsBurst(), text("cfg.help.connection.packets-burst", n)));
            l.add(optText("connection." + n + ".max-frame-bytes", sl.maxFrameBytes(), text("cfg.help.connection.max-frame-bytes", n)));
            if (st != ConnectionState.PLAY) {
                l.add(optText("connection." + n + ".timeout-seconds", sl.timeoutSeconds(), text("cfg.help.connection.timeout-seconds", n)));
            }
        }
        l.add(opt("limits.chat-length", c.chatLength(), "cfg.help.limits.chat-length"));
        l.add(opt("limits.command-length", c.commandLength(), "cfg.help.limits.command-length"));
        l.add(opt("limits.use-window-ms", c.useWindowMs(), "cfg.help.limits.use-window-ms"));
        l.add(opt("limits.tab-spam", c.tabSpam(), "cfg.help.limits.tab-spam"));
        l.add(opt("limits.recipe-spam", c.recipeSpam(), "cfg.help.limits.recipe-spam"));
        l.add(opt("limits.packet-overrides", "", "cfg.help.limits.packet-overrides"));
        l.add(opt("limits.book.page-bytes", c.bookPageBytes(), "cfg.help.limits.book.page-bytes"));
        l.add(opt("limits.book.total-percent", c.bookTotalPercent(), "cfg.help.limits.book.total-percent"));
        l.add(opt("connection.bytes-per-second", c.bytesPerSecond(), "cfg.help.connection.bytes-per-second"));
        l.add(opt("connection.bytes-burst", c.bytesBurst(), "cfg.help.connection.bytes-burst"));
        l.add(opt("limits.item.display-name", c.displayNameLength(), "cfg.help.limits.item.display-name"));
        l.add(opt("limits.item.item-name", c.itemNameLength(), "cfg.help.limits.item.item-name"));
        l.add(opt("limits.item.lore-line", c.loreLineLength(), "cfg.help.limits.item.lore-line"));
        l.add(opt("limits.item.book-page", c.bookPageLength(), "cfg.help.limits.item.book-page"));
        l.add(opt("limits.item.book-author", c.bookAuthorLength(), "cfg.help.limits.item.book-author"));
        return l;
    }

    /** 이 파일에 쓰는 모든 키. */
    public static Set<String> keys() {
        Set<String> k = new LinkedHashSet<>();
        for (Section s : sections()) for (Option o : s.options()) k.add(o.key());
        return k;
    }

    private static final String[] HEADER = {"cfg.file.header-1", "cfg.file.header-2", "cfg.file.header-3"};

    private static String header(String lang) {
        StringBuilder sb = new StringBuilder();
        for (String k : HEADER) sb.append("# ").append(text(k).in(lang)).append('\n');
        return sb.toString();
    }

    private static String titleLine(Text title, String lang) { return "# ===== " + title.in(lang) + " ====="; }

    private static Text autoAdded(Text title) { return lang -> oneLine(Lang.in(lang, "cfg.file.auto-added", title.in(lang))); }

    /**
     * 없으면 모든 옵션으로 만들고, 있으면 아직 적히지 않은 옵션(주석으로 적힌 것 포함)만 덧붙이고 Furnace 가 쓴 설명을 서버 언어로 맞춘다.
     * 쓰기에 실패하면 IOException — 호출자는 경고만 남기고 기본값으로 계속한다.
     */
    public static Result ensure(Path path) throws IOException {
        String lang = Lang.language();
        if (!Files.exists(path)) {
            StringBuilder sb = new StringBuilder(header(lang));
            for (Section s : sections()) appendSection(sb, s.title(), s.options(), lang);
            Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
            return Result.CREATED;
        }
        boolean translated = translate(path, lang);
        String text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);   // 잘못된 바이트는 대체 문자로(예외 없음) — 키 찾기에만 쓴다
        Set<String> present = writtenKeys(text);
        StringBuilder sb = new StringBuilder();
        for (Section s : sections()) {
            List<Option> missing = s.options().stream().filter(o -> !present.contains(o.key())).toList();
            if (!missing.isEmpty()) appendSection(sb, autoAdded(s.title()), missing, lang);
        }
        if (sb.isEmpty()) return translated ? Result.TRANSLATED : Result.UNCHANGED;
        String prefix = text.isEmpty() || text.endsWith("\n") ? "" : System.lineSeparator();
        Files.writeString(path, prefix + sb, StandardCharsets.UTF_8, java.nio.file.StandardOpenOption.APPEND);
        return Result.APPENDED;
    }

    private static void appendSection(StringBuilder sb, Text title, List<Option> options, String lang) {
        sb.append('\n').append(titleLine(title, lang)).append('\n');
        for (Option o : options) {
            sb.append("# ").append(o.help().in(lang)).append('\n');
            sb.append(o.commented() ? "#" : "").append(o.key()).append('=').append(o.value()).append('\n');
        }
    }

    /** 파일의 Furnace 설명을 그 언어로 바꾼다. 바꿨으면 참. UTF-8 이 아닌 파일은 다른 글자를 깨뜨릴 수 있어 손대지 않는다. */
    private static boolean translate(Path path, String lang) throws IOException {
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(Files.readAllBytes(path))).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            return false;
        }
        String out = translated(text, lang);
        if (out.equals(text)) return false;
        SafeWrite.replace(path, out);
        return true;
    }

    /**
     * 다른 언어의 Furnace 설명과 글자까지 같은 주석 줄만 바꾼 글. 설명은 바로 아래 줄이 그 키일 때만, 구역 제목·머리말은 줄 전체가 같을 때만 —
     * 사람이 고치거나 새로 쓴 주석은 어느 언어의 설명과도 같지 않아 그대로 남는다.
     */
    static String translated(String text, String lang) {
        java.util.Map<String, String> fixed = new java.util.HashMap<>(), help = new java.util.HashMap<>();
        List<Section> sections = sections();
        for (String other : Lang.available()) {
            if (other.equals(lang)) continue;
            fixed.put("# " + text(ConfigMigration.VERSION_COMMENT).in(other), "# " + text(ConfigMigration.VERSION_COMMENT).in(lang));
            for (String k : HEADER) fixed.put("# " + text(k).in(other), "# " + text(k).in(lang));
            for (Section s : sections) {
                for (Text t : List.of(s.title(), autoAdded(s.title()))) fixed.put(titleLine(t, other), titleLine(t, lang));
                for (Option o : s.options()) help.put(o.key() + "\n# " + o.help().in(other), "# " + o.help().in(lang));
            }
        }
        String[] lines = text.split("(?<=\n)", -1);   // 줄 끝 모양(\r\n)을 그대로 둔다
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String body = lines[i].stripTrailing(), to = null;
            if (body.startsWith("# ")) {
                to = fixed.get(body);
                Matcher m = i + 1 < lines.length ? KEY_LINE.matcher(lines[i + 1]) : null;
                if (to == null && m != null && m.find()) to = help.get(m.group(1) + "\n" + body);
            }
            sb.append(to == null ? lines[i] : to + lines[i].substring(body.length()));
        }
        return sb.toString();
    }

    // 키 줄: 앞 공백, 주석 표시(#·!)와 공백을 지난 뒤 키, 그 뒤 = : 공백 중 하나. 설명 주석("# 플레이어 한 명에게…")은 키 모양이 아니라 걸리지 않는다.
    private static final Pattern KEY_LINE = Pattern.compile("^\\s*[#!]?\\s*([^\\s=:#!]+)\\s*[=:]");

    /** 파일에 이미 적힌 키(주석으로 적힌 것 포함). */
    static Set<String> writtenKeys(String text) {
        Set<String> keys = new LinkedHashSet<>();
        for (String line : text.split("\\R")) {
            Matcher m = KEY_LINE.matcher(line);
            if (m.find()) keys.add(m.group(1));
        }
        return keys;
    }
}
