package org.bukkit.plugin.java;

import com.google.common.base.Charsets;
import com.google.common.base.Preconditions;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLConnection;
import org.bukkit.generator.BiomeProvider;
import org.bukkit.generator.ChunkGenerator;
import org.bukkit.plugin.PluginLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import java.util.List;
import java.util.Locale;
import org.bukkit.Server;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.PluginBase;
import org.bukkit.plugin.PluginDescriptionFile;
import org.domi.furnace.compat.paper.BukkitPluginAdapter;
import org.domi.furnace.compat.paper.PluginInit;
import org.domi.furnace.compat.paper.PluginLoaders;

/**
 * Bukkit 플러그인의 바탕 클래스. 인스턴스는 호환 모듈이 플러그인 jar 의 메인 클래스를 만들 때 환경을 걸어 두고 만든다 —
 * 직접 {@code new} 하면 IllegalStateException.
 */
public abstract class JavaPlugin extends PluginBase {

    private final PluginInit init;
    /** Paper: 수명주기 관리자 — onEnable 이 끝나면 등록이 닫힌다. */
    private final io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager<org.bukkit.plugin.Plugin> lifecycleEventManager =
            org.domi.furnace.compat.lifecycle.PluginLifecycleManager.forPlugin(this);
    private FileConfiguration newConfig;
    private File configFile;
    private boolean naggable = true;

    public JavaPlugin() {
        PluginInit i = PluginInit.take();
        if (i == null) throw new IllegalStateException("JavaPlugin requires to be created by Furnace's Bukkit compatibility loader");
        this.init = i;
        this.configFile = new File(i.dataFolder(), "config.yml");
    }

    /** Paper 시험용 초기화 생성자: 서버가 만든 플러그인에서는 쓸 수 없다. */
    @Deprecated(forRemoval = true)
    protected JavaPlugin(final JavaPluginLoader loader, final PluginDescriptionFile description, final File dataFolder, final File file) {
        if (PluginLoaders.of(this.getClass().getClassLoader()) != null) {
            throw new IllegalStateException("Cannot use initialization constructor at runtime");
        }
        this.init = PluginInit.manual(description, java.util.logging.Logger.getLogger(description.getName()), dataFolder, file, this.getClass().getClassLoader());
        this.configFile = new File(dataFolder, "config.yml");
    }

    @Override
    public final File getDataFolder() { return init.dataFolder(); }

    /** Paper: 모든 플러그인이 같은 위임 로더를 돌려준다. */
    @Override
    @Deprecated(forRemoval = true)
    public final org.bukkit.plugin.PluginLoader getPluginLoader() { return LoaderHolder.INSTANCE; }

    private static final class LoaderHolder {
        static final org.bukkit.plugin.PluginLoader INSTANCE = new io.papermc.paper.plugin.manager.DummyBukkitPluginLoader();
    }

    @Override
    public final PluginDescriptionFile getDescription() { return init.description(); }

    /** Paper: plugin.yml 플러그인의 pluginMeta 는 설명 파일 그 자체. */
    @Override
    public final io.papermc.paper.plugin.configuration.PluginMeta getPluginMeta() { return init.description(); }

    @Override
    public final io.papermc.paper.plugin.lifecycle.event.LifecycleEventManager<org.bukkit.plugin.Plugin> getLifecycleManager() { return lifecycleEventManager; }

    @Override
    public FileConfiguration getConfig() {
        if (newConfig == null) reloadConfig();
        return newConfig;
    }

    @Override
    public void reloadConfig() {
        newConfig = YamlConfiguration.loadConfiguration(configFile);
        InputStream def = getResource("config.yml");
        if (def == null) return;
        try (Reader r = new InputStreamReader(def, StandardCharsets.UTF_8)) {
            newConfig.setDefaults(YamlConfiguration.loadConfiguration(r));
        } catch (IOException e) {
            getLogger().log(Level.SEVERE, org.domi.furnace.compat.i18n.CompatLang.t("compat.default-config-unreadable"), e);
        }
    }

    @Override
    public void saveConfig() {
        try {
            getConfig().save(configFile);
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Could not save config to " + configFile, ex);
        }
    }

    @Override
    public void saveDefaultConfig() {
        if (!configFile.exists()) saveResource("config.yml", false);
    }

    @Override
    public void saveResource(String resourcePath, boolean replace) {
        if (resourcePath == null || resourcePath.isEmpty()) throw new IllegalArgumentException("ResourcePath cannot be null or empty");
        resourcePath = resourcePath.replace('\\', '/');
        InputStream in = getResource(resourcePath);
        if (in == null) throw new IllegalArgumentException("The embedded resource '" + resourcePath + "' cannot be found in " + init.jar());
        File outFile = new File(getDataFolder(), resourcePath);
        // 데이터 폴더 밖으로 나가는 경로(../)는 막는다
        try {
            if (!outFile.getCanonicalPath().startsWith(getDataFolder().getCanonicalPath() + File.separator)) {
                in.close();
                throw new IllegalArgumentException("resourcePath is outside the data folder: " + resourcePath);
            }
            if (outFile.exists() && !replace) {
                getLogger().log(Level.WARNING, "Could not save " + outFile.getName() + " to " + outFile + " because " + outFile.getName() + " already exists.");
                in.close();
                return;
            }
            File parent = outFile.getParentFile();
            if (parent != null) Files.createDirectories(parent.toPath());
            try (in) {
                Files.copy(in, outFile.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            getLogger().log(Level.SEVERE, "Could not save " + outFile.getName() + " to " + outFile, ex);
        }
    }

    @Override
    public InputStream getResource(String filename) {
        if (filename == null) throw new IllegalArgumentException("Filename cannot be null");
        return init.loader().getResourceAsStream(filename);
    }

    /** jar 안의 텍스트 파일(없으면 null). Paper 와 같이 protected final. */
    protected final Reader getTextResource(String file) {
        InputStream in = getResource(file);
        return in == null ? null : new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    /** Paper 와 같이 덮어쓸 수 있다(final 아님). */
    protected File getFile() { return init.jar(); }

    protected final ClassLoader getClassLoader() { return init.loader(); }

    @Override
    public final Server getServer() { return Bukkit.getServer(); }

    @Override
    public final boolean isEnabled() { return init.owner() != null && init.owner().isEnabled(); }

    @Override
    public final boolean isNaggable() { return naggable; }

    @Override
    public final void setNaggable(boolean canNag) { this.naggable = canNag; }

    @Override
    public void onLoad() {}

    @Override
    public void onEnable() {}

    @Override
    public void onDisable() {}

    /** Paper 는 final 이 아니다 — 자기 로거를 돌려주도록 덮어쓰는 플러그인(Multiverse·LagFixer 등)이 있다. */
    @Override
    public Logger getLogger() { return init.logger(); }

    /**
     * Paper: 켜짐 상태를 바꾼다. Furnace 에서는 플러그인 관리자의 켜기·끄기로 넘겨(FurnacePlugin#setEnabled) 수명 함수와
     * 명령·구독·예약 작업 정리가 함께 돈다. onEnable 안에서 false 로 부르면 그 자리에서 onDisable 이 돈다(Paper 와 같다).
     */
    public final void setEnabled(final boolean enabled) {
        BukkitPluginAdapter owner = init.owner();
        if (owner != null && owner.isEnabled() != enabled) owner.setEnabled(enabled);
    }

    @Override
    public ChunkGenerator getDefaultWorldGenerator(String worldName, String id) { return null; }

    @Override
    public BiomeProvider getDefaultBiomeProvider(String worldName, String id) { return null; }

    /**
     * plugin.yml 의 {@code commands:} 에 적은 명령(없으면 null). 켜지기 직전에 만들어지므로 onLoad 에서는 아직 null 이다.
     * 실행기를 정하지 않으면 이 플러그인({@link #onCommand})이 실행기다.
     */
    public PluginCommand getCommand(String name) {
        String alias = name.toLowerCase(Locale.ROOT);
        PluginCommand command = getServer().getPluginCommand(alias);
        if (command == null || command.getPlugin() != this) {
            command = getServer().getPluginCommand(init.description().getName().toLowerCase(Locale.ROOT) + ":" + alias);
        }
        if (command != null && command.getPlugin() == this) return command;
        return null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) { return false; }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) { return null; }

    /** 이 클래스를 만든 플러그인 인스턴스. 정적 초기화 중이라면 IllegalStateException. */
    public static <T extends JavaPlugin> T getPlugin(Class<T> clazz) {
        if (clazz == null) throw new IllegalArgumentException("Null class cannot have a plugin");
        if (!JavaPlugin.class.isAssignableFrom(clazz)) throw new IllegalArgumentException(clazz + " does not extend " + JavaPlugin.class);
        return clazz.cast(providing(clazz));
    }

    /** 이 클래스를 올린 플러그인. 플러그인 jar 의 클래스가 아니면 IllegalArgumentException. */
    public static JavaPlugin getProvidingPlugin(Class<?> clazz) {
        if (clazz == null) throw new IllegalArgumentException("Null class cannot have a plugin");
        return providing(clazz);
    }

    private static JavaPlugin providing(Class<?> clazz) {
        BukkitPluginAdapter adapter = PluginLoaders.of(clazz.getClassLoader());
        if (adapter == null) throw new IllegalArgumentException(clazz + " is not provided by a Bukkit plugin class loader");
        JavaPlugin plugin = adapter.javaPlugin();
        if (plugin == null) throw new IllegalStateException("Cannot get plugin for " + clazz + " from a static initializer");
        return plugin;
    }

    @Override
    public String toString() { return init.description().getFullName(); }

}
