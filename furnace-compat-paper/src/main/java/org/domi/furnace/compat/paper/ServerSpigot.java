package org.domi.furnace.compat.paper;

import org.bukkit.entity.SpawnCategory;
import org.bukkit.configuration.file.YamlConfiguration;
import org.domi.furnace.compat.CompatInternals;

/**
 * {@code Server#spigot()}: {@code getBukkitConfig()} 가 bukkit.yml 과 같은 키에 Furnace 의 실제 값을 담아 준다(처음 부를 때 한 번 만든다 —
 * Paper 처럼 같은 객체). Furnace 에 대응하는 값이 없는 키({@code chunk-gc.period-in-ticks}, {@code settings.connection-throttle}·{@code update-folder}·
 * {@code use-map-color-cache})는 지어내지 않고 빼서 {@code get…(경로, 기본값)} 이 기본값을 준다.
 */
public final class ServerSpigot extends org.bukkit.Server.Spigot {

    private final org.bukkit.Server server;
    private volatile YamlConfiguration bukkit;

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
