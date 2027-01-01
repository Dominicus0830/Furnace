package org.bukkit.plugin.java;

import io.papermc.paper.command.brigadier.BasicCommand; // api-copy:import
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents; // api-copy:import
import java.util.Collection; // api-copy:import
import java.util.Collections; // api-copy:import
import org.bukkit.plugin.PluginLoader; // api-copy:import
import org.jetbrains.annotations.ApiStatus; // api-copy:import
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
    // Paper JavaPlugin 과 같은 이름·형식의 필드다. 플러그인이 리플렉션으로 읽고 바꾼다(EssentialsX 는 logger 를 갈아 끼운다) —
    // 아래 접근자는 이 필드를 돌려줘야 바꾼 값이 보인다.
    private org.bukkit.plugin.PluginLoader loader;
    private Server server;
    private File file;
    private PluginDescriptionFile description;
    private io.papermc.paper.plugin.configuration.PluginMeta pluginMeta;
    private File dataFolder;
    private ClassLoader classLoader;
    private Logger logger;
    private FileConfiguration newConfig;
    private File configFile;
    private boolean naggable = true;

    public JavaPlugin() {
        PluginInit i = PluginInit.take();
        if (i == null) throw new IllegalStateException("JavaPlugin requires to be created by Furnace's Bukkit compatibility loader");
        this.init = i;
        setUp();
        // Paper 처럼 로더에 플러그인을 알린다. 부트스트래퍼가 다른 로더의 클래스로 만든 플러그인은 그 로더에 둔다
        if (getClass().getClassLoader() instanceof io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader l) l.init(this);
    }

    /** Paper 시험용 초기화 생성자: 서버가 만든 플러그인에서는 쓸 수 없다. */
    @Deprecated(forRemoval = true)
    protected JavaPlugin(final JavaPluginLoader loader, final PluginDescriptionFile description, final File dataFolder, final File file) {
        if (PluginLoaders.of(this.getClass().getClassLoader()) != null) {
            throw new IllegalStateException("Cannot use initialization constructor at runtime");
        }
        this.init = PluginInit.manual(description, java.util.logging.Logger.getLogger(description.getName()), dataFolder, file, this.getClass().getClassLoader());
        setUp();
    }

    private void setUp() {
        this.server = Bukkit.getServer();
        this.file = init.jar();
        this.description = init.description();
        this.pluginMeta = init.description();
        this.dataFolder = init.dataFolder();
        this.classLoader = init.loader();
        this.logger = init.logger();
        this.configFile = new File(init.dataFolder(), "config.yml");
    }

    @Override
    public final File getDataFolder() { return dataFolder; }

    /** Paper: 모든 플러그인이 같은 위임 로더를 돌려준다. */
    @Override
    @Deprecated(forRemoval = true)
    public final org.bukkit.plugin.PluginLoader getPluginLoader() {
        if (loader == null) loader = LoaderHolder.INSTANCE;
        return loader;
    }

    private static final class LoaderHolder {
        static final org.bukkit.plugin.PluginLoader INSTANCE = new io.papermc.paper.plugin.manager.DummyBukkitPluginLoader();
    }

    @Override
    public final PluginDescriptionFile getDescription() { return description; }

    /** Paper: plugin.yml 플러그인의 pluginMeta 는 설명 파일 그 자체. */
    @Override
    public final io.papermc.paper.plugin.configuration.PluginMeta getPluginMeta() { return pluginMeta; }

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
        if (in == null) throw new IllegalArgumentException("The embedded resource '" + resourcePath + "' cannot be found in " + file);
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
        return classLoader.getResourceAsStream(filename);
    }

    /** jar 안의 텍스트 파일(없으면 null). Paper 와 같이 protected final. */
    protected final Reader getTextResource(String file) {
        InputStream in = getResource(file);
        return in == null ? null : new InputStreamReader(in, StandardCharsets.UTF_8);
    }

    /** Paper 와 같이 덮어쓸 수 있다(final 아님). */
    protected File getFile() { return file; }

    protected final ClassLoader getClassLoader() { return classLoader; }

    @Override
    public final Server getServer() { return server != null ? server : Bukkit.getServer(); }

    @Override
    public final boolean isEnabled() { return init.owner() != null && init.owner().bukkitEnabled(); }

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
    public Logger getLogger() { return logger; }

    /**
     * Paper: 켜짐 상태를 바꾼다. Furnace 에서는 플러그인 관리자의 켜기·끄기로 넘겨(FurnacePlugin#setEnabled) 수명 함수와
     * 명령·구독·예약 작업 정리가 함께 돈다. onEnable 안에서 false 로 부르면 그 자리에서 onDisable 이 돈다(Paper 와 같다).
     */
    public final void setEnabled(final boolean enabled) {
        BukkitPluginAdapter owner = init.owner();
        if (owner != null && owner.bukkitEnabled() != enabled && (enabled || owner.isEnabled())) owner.setEnabled(enabled);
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


    /**
     * Registers a command for this plugin. Only valid to be called inside {@link #onEnable()}.
     *
     * <p>Commands have certain overriding behavior:
     * <ul>
     *   <li>Aliases will not override already existing commands (excluding namespaced ones)</li>
     *   <li>Aliases are <b>not</b> Brigadier redirects, they just copy the command to a different label</li>
     *   <li>The main command/namespaced label will override already existing commands</li>
     * </ul>
     *
     * @param label        the label of the to-be-registered command
     * @param basicCommand the basic command instance to register
     * @see LifecycleEvents#COMMANDS
     */
    @ApiStatus.Experimental
    public void registerCommand(final String label, final BasicCommand basicCommand) {
        this.registerCommand(label, null, Collections.emptyList(), basicCommand);
    }

    /**
     * Registers a command for this plugin. Only valid to be called inside {@link #onEnable()}.
     *
     * <p>Commands have certain overriding behavior:
     * <ul>
     *   <li>Aliases will not override already existing commands (excluding namespaced ones)</li>
     *   <li>Aliases are <b>not</b> Brigadier redirects, they just copy the command to a different label</li>
     *   <li>The main command/namespaced label will override already existing commands</li>
     * </ul>
     *
     * @param label        the label of the to-be-registered command
     * @param description  the help description for the root literal node
     * @param basicCommand the basic command instance to register
     * @see LifecycleEvents#COMMANDS
     */
    @ApiStatus.Experimental
    public void registerCommand(final String label, final String description, final BasicCommand basicCommand) {
        this.registerCommand(label, description, Collections.emptyList(), basicCommand);
    }

    /**
     * Registers a command for this plugin. Only valid to be called inside {@link #onEnable()}.
     *
     * <p>Commands have certain overriding behavior:
     * <ul>
     *   <li>Aliases will not override already existing commands (excluding namespaced ones)</li>
     *   <li>Aliases are <b>not</b> Brigadier redirects, they just copy the command to a different label</li>
     *   <li>The main command/namespaced label will override already existing commands</li>
     * </ul>
     *
     * @param label        the label of the to-be-registered command
     * @param aliases      a collection of aliases to register the basic command under.
     * @param basicCommand the basic command instance to register
     * @see LifecycleEvents#COMMANDS
     */
    @ApiStatus.Experimental
    public void registerCommand(final String label, final Collection<String> aliases, final BasicCommand basicCommand) {
        this.registerCommand(label, null, aliases, basicCommand);
    }

    /**
     * Registers a command for this plugin. Only valid to be called inside {@link #onEnable()}.
     *
     * <p>Commands have certain overriding behavior:
     * <ul>
     *   <li>Aliases will not override already existing commands (excluding namespaced ones)</li>
     *   <li>Aliases are <b>not</b> Brigadier redirects, they just copy the command to a different label</li>
     *   <li>The main command/namespaced label will override already existing commands</li>
     * </ul>
     *
     * @param label        the label of the to-be-registered command
     * @param description  the help description for the root literal node
     * @param aliases      a collection of aliases to register the basic command under.
     * @param basicCommand the basic command instance to register
     * @see LifecycleEvents#COMMANDS
     */
    @ApiStatus.Experimental
    public void registerCommand(final String label, final String description, final Collection<String> aliases, final BasicCommand basicCommand) {
        this.getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            event.registrar().register(label, description, aliases, basicCommand);
        });
    }
}
