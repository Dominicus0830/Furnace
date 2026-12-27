package org.bukkit.plugin.java;

import io.papermc.paper.plugin.configuration.PluginMeta;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import io.papermc.paper.plugin.provider.entrypoint.DependencyContext;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import org.bukkit.plugin.PluginDescriptionFile;
import org.domi.furnace.api.plugin.PluginJarLoader;
import org.domi.furnace.compat.paper.ForeignLoaders;
import org.domi.furnace.compat.paper.PluginDependencies;

/**
 * plugin.yml 플러그인의 클래스로더(Paper 와 같은 이름·필드 — 플러그인이 형변환하거나 {@code plugin}·{@code pluginInit} 을 리플렉션으로 만진다,
 * PlugManX). 찾기는 서버 몸통({@link PluginJarLoader})이 한다.
 */
public final class PluginClassLoader extends PluginJarLoader implements ConfiguredPluginClassLoader {

    static {
        ClassLoader.registerAsParallelCapable();
    }

    private final PluginDescriptionFile description;
    private final File dataFolder;
    private final File file;
    JavaPlugin plugin;
    private JavaPlugin pluginInit;
    private final PluginClassLoaderGroup classLoaderGroup;
    public DependencyContext dependencyContext = PluginDependencies.INSTANCE;

    /** 호환 계층 전용. */
    public PluginClassLoader(Spec spec, PluginDescriptionFile description, File dataFolder, File file) throws MalformedURLException {
        super(spec);
        this.description = description;
        this.dataFolder = dataFolder;
        this.file = file;
        this.classLoaderGroup = PaperClassLoaderStorage.instance().registerSpigotGroup(this);
    }

    /** Paper 의 생성자 꼴. 라이브러리 로더와 열린 jar 는 쓰지 않고 파일에서 다시 읽는다. */
    public PluginClassLoader(ClassLoader parent, PluginDescriptionFile description, File dataFolder, File file, ClassLoader libraryLoader,
            java.util.jar.JarFile jar, DependencyContext dependencyContext) throws IOException {
        this(new Spec(file.toPath(), false, java.util.List.of(), null, parent, true, null), description, dataFolder, file);
        this.dependencyContext = dependencyContext;
    }

    @Override
    protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException { return super.loadClass(name, resolve); }

    @Override
    public Class<?> loadClass(String name, boolean resolve, boolean checkGlobal, boolean checkLibraries) throws ClassNotFoundException {
        if (checkGlobal) return loadClass(name, resolve);
        // Paper: 라이브러리는 서버를 부모로 둔 따로 된 로더라, 그것이 있으면 서버의 클래스도 나온다
        Class<?> c = findForOthers(name, checkLibraries, checkLibraries && hasLibraries());
        if (c == null) throw new ClassNotFoundException(name);
        return c;
    }

    @Override
    protected Class<?> findElsewhere(String name) { return ForeignLoaders.find(name); }

    @Override
    public PluginMeta getConfiguration() { return description; }

    @Override
    public void init(JavaPlugin plugin) { initialize(plugin); }

    /** JavaPlugin 생성자가 부른다. 한 로더에 플러그인은 하나다. */
    public synchronized void initialize(JavaPlugin javaPlugin) {
        if (javaPlugin == null) throw new IllegalArgumentException("Initializing plugin cannot be null");
        if (javaPlugin.getClass().getClassLoader() != this) throw new IllegalArgumentException("Cannot initialize plugin outside of this class loader");
        if (plugin != null || pluginInit != null) throw new IllegalArgumentException("Plugin already initialized!");
        pluginInit = javaPlugin;
        plugin = javaPlugin;
    }

    @Override
    public JavaPlugin getPlugin() { return plugin; }

    @Override
    public PluginClassLoaderGroup getGroup() { return classLoaderGroup; }

    @Override
    public void detached() { PaperClassLoaderStorage.instance().unregisterClassloader(this); }

    @Override
    public void close() throws IOException {
        detached();
        super.close();
    }

    @Override
    public String toString() { return "PluginClassLoader{plugin=" + plugin + ", pluginEnabled=" + (plugin == null ? "uninitialized" : plugin.isEnabled()) + ", url=" + file + "}"; }
}
