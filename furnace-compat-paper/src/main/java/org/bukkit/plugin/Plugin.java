package org.bukkit.plugin;

import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.jetbrains.annotations.NotNull;
import java.io.File;
import java.io.InputStream;
import java.util.logging.Logger;
import org.bukkit.Server;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.file.FileConfiguration;

/** Bukkit 플러그인. 본체는 명령의 기본 실행기·완성기이기도 하다({@link TabExecutor}) — {@code JavaPlugin#getCommand} 의 기본 실행기. */
public interface Plugin extends TabExecutor, io.papermc.paper.plugin.lifecycle.event.LifecycleEventOwner, net.kyori.adventure.key.Namespaced {

    File getDataFolder();

    /** Paper: 모든 플러그인이 같은 위임 로더를 돌려준다(오래된 API). */
    @Deprecated(forRemoval = true)
    PluginLoader getPluginLoader();

    PluginDescriptionFile getDescription();

    /** Paper: 플러그인 설명(plugin.yml 플러그인은 PluginDescriptionFile 그대로). */
    @Override
    io.papermc.paper.plugin.configuration.PluginMeta getPluginMeta();

    /** Paper: 이 플러그인의 수명주기 처리기 등록 창구(onEnable 이 끝나기 전까지만 걸 수 있다). */
    io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager<Plugin> getLifecycleManager();

    FileConfiguration getConfig();

    /** jar 안의 파일(없으면 null). */
    InputStream getResource(String filename);

    void saveConfig();

    void saveDefaultConfig();

    void saveResource(String resourcePath, boolean replace);

    void reloadConfig();

    Server getServer();

    boolean isEnabled();

    /** @deprecated Paper: 사용되지 않는 옛 설정(기본 true). */
    @Deprecated
    boolean isNaggable();

    /** @deprecated Paper: 사용되지 않는 옛 설정. */
    @Deprecated
    void setNaggable(boolean canNag);

    void onDisable();

    void onLoad();

    void onEnable();

    Logger getLogger();

    /** Paper: SLF4J·log4j 로거 이름은 plugin.yml 의 prefix, 없으면 플러그인 이름(줄 앞 [이름]). */
    default net.kyori.adventure.text.logger.slf4j.ComponentLogger getComponentLogger() {
        return net.kyori.adventure.text.logger.slf4j.ComponentLogger.logger(getSLF4JLogger().getName());
    }

    default org.slf4j.Logger getSLF4JLogger() {
        String prefix = getDescription().getPrefix();
        return org.slf4j.LoggerFactory.getLogger(prefix != null ? prefix : getName());
    }

    /** Paper: log4j 로거(오래된 API, getSLF4JLogger 를 쓰라는 표시). */
    @Deprecated
    default org.apache.logging.log4j.Logger getLog4JLogger() {
        return org.apache.logging.log4j.LogManager.getLogger(getSLF4JLogger().getName());
    }

    String getName();

    /** 서버 설정이 이 플러그인을 월드 생성기로 고를 때(bukkit.yml·WorldCreator#generator(String)) 줄 생성기. 기본 없음. */
    default org.bukkit.generator.ChunkGenerator getDefaultWorldGenerator(String worldName, String id) { return null; }

    /** 그 바이옴 공급자판. 기본 없음. */
    default org.bukkit.generator.BiomeProvider getDefaultBiomeProvider(String worldName, String id) { return null; }

    // Paper start - add getDataPath()
    /**
     * Returns the path that the plugin data files are located in.
     * The folder may not yet exist.
     *
     * @see #getDataFolder()
     * @return The folder
     */
    default @NotNull java.nio.file.Path getDataPath() {
        return getDataFolder().toPath();
    }



}
