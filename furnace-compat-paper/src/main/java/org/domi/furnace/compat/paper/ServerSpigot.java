package org.domi.furnace.compat.paper;

import java.util.List;
import java.util.Map;
import org.bukkit.entity.SpawnCategory;
import org.bukkit.configuration.file.YamlConfiguration;
import org.domi.furnace.compat.CompatInternals;
import org.spigotmc.SpigotConfig;

/**
 * {@code Server#spigot()}: {@code getBukkitConfig()} 가 bukkit.yml 과 같은 키에 Furnace 의 실제 값을 담아 준다(처음 부를 때 한 번 만든다 —
 * Paper 처럼 같은 객체). Furnace 에 대응하는 값이 없는 키({@code chunk-gc.period-in-ticks}, {@code settings.connection-throttle}·{@code update-folder}·
 * {@code use-map-color-cache})는 지어내지 않고 빼서 {@code get…(경로, 기본값)} 이 기본값을 준다.
 * {@code getSpigotConfig()}·{@code getPaperConfig()} 도 같은 방식으로, 서버가 쓰는 값만 원래 파일의 키 이름으로 담는다(부를 때마다 지금 값).
 */
public final class ServerSpigot extends org.bukkit.Server.Spigot {

    private final org.bukkit.Server server;
    private volatile YamlConfiguration bukkit;
    private final YamlConfiguration paper = new YamlConfiguration();

    private static final List<String> PAPER_GLOBAL = List.of("unsupported-settings.allow-piston-duplication",
            "item-validation.resolve-selectors-in-books", "block-updates.disable-noteblock-updates", "block-updates.disable-tripwire-updates",
            "block-updates.disable-chorus-plant-updates", "block-updates.disable-mushroom-block-updates");
    private static final List<String> PAPER_WORLD = List.of("fixes.fix-curing-zombie-villager-discount-exploit",
            "entities.behavior.phantoms-do-not-spawn-on-creative-players", "entities.behavior.phantoms-only-attack-insomniacs",
            "entities.behavior.player-insomnia-start-ticks");

    public ServerSpigot(org.bukkit.Server server) { this.server = server; }

    @Override
    public YamlConfiguration getBukkitConfig() {
        YamlConfiguration c = bukkit;
        if (c == null) {
            synchronized (this) {
                c = bukkit;
                if (c == null) bukkit = c = build();
            }
        }
        return c;
    }

    @Override
    public synchronized YamlConfiguration getSpigotConfig() {
        YamlConfiguration c = SpigotConfig.config;
        Map<String, String> v = values();
        c.set("settings.moved-too-quickly-multiplier", SpigotConfig.movedTooQuicklyMultiplier);
        c.set("settings.moved-wrongly-threshold", SpigotConfig.movedWronglyThreshold);
        number(c, "settings.attribute.maxHealth.max", v.get("attribute.max-health.max"));
        number(c, "settings.attribute.movementSpeed.max", v.get("attribute.movement-speed.max"));
        number(c, "settings.attribute.attackDamage.max", v.get("attribute.attack-damage.max"));
        c.set("settings.sample-count", SpigotConfig.playerSample);
        c.set("settings.log-villager-deaths", SpigotConfig.logVillagerDeaths);
        c.set("settings.log-named-deaths", SpigotConfig.logNamedDeaths);
        c.set("commands.log", SpigotConfig.logCommands);
        c.set("commands.spam-exclusions", SpigotConfig.spamExclusions);
        c.set("commands.silent-commandblock-console", SpigotConfig.silentCommandBlocks);
        c.set("players.disable-saving", SpigotConfig.disablePlayerDataSaving);
        c.set("stats.disable-saving", SpigotConfig.disableStatSaving);
        c.set("advancements.disable-saving", SpigotConfig.disableAdvancementSaving);
        c.set("messages.whitelist", SpigotConfig.whitelistMessage);
        c.set("messages.server-full", SpigotConfig.serverFullMessage);
        c.set("messages.unknown-command", SpigotConfig.unknownCommandMessage);
        c.set("messages.outdated-client", SpigotConfig.outdatedClientMessage);
        c.set("messages.outdated-server", SpigotConfig.outdatedServerMessage);
        c.set("world-settings.default.view-distance", server.getViewDistance());
        c.set("world-settings.default.simulation-distance", server.getSimulationDistance());
        return c;
    }

    @Override
    public synchronized YamlConfiguration getPaperConfig() {
        YamlConfiguration c = paper;
        Map<String, String> v = values();
        for (String key : PAPER_GLOBAL) flag(c, key, v.get(key));
        for (String key : PAPER_WORLD) {
            String value = v.get(key);
            if (value == null) continue;
            String path = "__________WORLDS__________.__defaults__." + key;
            if (key.endsWith("-ticks")) c.set(path, Integer.parseInt(value));
            else c.set(path, Boolean.parseBoolean(value));
        }
        return c;
    }

    private static Map<String, String> values() { return CompatInternals.get().paperSettings(); }

    private static void flag(YamlConfiguration c, String key, String value) {
        if (value != null) c.set(key, Boolean.parseBoolean(value));
    }

    private static void number(YamlConfiguration c, String key, String value) {
        if (value != null) c.set(key, Double.parseDouble(value));
    }

    private YamlConfiguration build() {
        YamlConfiguration c = new YamlConfiguration();
        c.set("settings.allow-end", server.getAllowEnd());
        c.set("settings.warn-on-overload", ((org.bukkit.craftbukkit.CraftServer) server).getWarnOnOverload());
        c.set("settings.permissions-file", CustomPermissions.fileName());
        c.set("settings.plugin-profiling", false);
        c.set("settings.query-plugins", ((org.bukkit.craftbukkit.CraftServer) server).getQueryPlugins());
        c.set("settings.deprecated-verbose", switch (server.getWarningState()) {
            case ON -> "true";
            case OFF -> "false";
            case DEFAULT -> "default";
        });
        c.set("settings.shutdown-message", server.getShutdownMessage());
        c.set("settings.minimum-api", "none");
        limit(c, "monsters", SpawnCategory.MONSTER);
        limit(c, "animals", SpawnCategory.ANIMAL);
        limit(c, "water-animals", SpawnCategory.WATER_ANIMAL);
        limit(c, "water-ambient", SpawnCategory.WATER_AMBIENT);
        limit(c, "water-underground-creature", SpawnCategory.WATER_UNDERGROUND_CREATURE);
        limit(c, "axolotls", SpawnCategory.AXOLOTL);
        limit(c, "ambient", SpawnCategory.AMBIENT);
        ticks(c, "animal-spawns", SpawnCategory.ANIMAL);
        ticks(c, "monster-spawns", SpawnCategory.MONSTER);
        ticks(c, "water-spawns", SpawnCategory.WATER_ANIMAL);
        ticks(c, "water-ambient-spawns", SpawnCategory.WATER_AMBIENT);
        ticks(c, "water-underground-creature-spawns", SpawnCategory.WATER_UNDERGROUND_CREATURE);
        ticks(c, "axolotl-spawns", SpawnCategory.AXOLOTL);
        ticks(c, "ambient-spawns", SpawnCategory.AMBIENT);
        c.set("ticks-per.autosave", CompatInternals.get().autosavePeriodTicks());
        c.set("aliases", "now-in-commands.yml");
        return c;
    }

    private void limit(YamlConfiguration c, String key, SpawnCategory category) { c.set("spawn-limits." + key, server.getSpawnLimit(category)); }

    private void ticks(YamlConfiguration c, String key, SpawnCategory category) { c.set("ticks-per." + key, server.getTicksPerSpawns(category)); }
}
