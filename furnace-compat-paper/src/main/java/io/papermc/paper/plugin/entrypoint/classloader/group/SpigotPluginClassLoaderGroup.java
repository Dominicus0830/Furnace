package io.papermc.paper.plugin.entrypoint.classloader.group;

import io.papermc.paper.plugin.provider.classloader.ClassLoaderAccess;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import java.util.function.Predicate;
import org.bukkit.plugin.java.PluginClassLoader;

/** Paper: plugin.yml 플러그인의 묶음 — 전역 목록을 그대로 보되, 남의 라이브러리는 의존하는 플러그인 것만 본다. */
public class SpigotPluginClassLoaderGroup extends SimpleListPluginClassLoaderGroup {

    private final Predicate<ConfiguredPluginClassLoader> libraryClassloaderPredicate;
    private final PluginClassLoader pluginClassLoader;

    public SpigotPluginClassLoaderGroup(GlobalPluginClassLoaderGroup globalPluginClassLoaderGroup, Predicate<ConfiguredPluginClassLoader> libraryClassloaderPredicate,
                                        PluginClassLoader pluginClassLoader) {
        super(globalPluginClassLoaderGroup.getClassLoaders());
        this.libraryClassloaderPredicate = libraryClassloaderPredicate;
        this.pluginClassLoader = pluginClassLoader;
    }

    /** 전역 목록을 빌려 쓰므로 여기서 더하거나 빼지 않는다. */
    @Override
    public void add(ConfiguredPluginClassLoader configuredPluginClassLoader) {}

    @Override
    public void remove(ConfiguredPluginClassLoader configuredPluginClassLoader) {}

    @Override
    public ClassLoaderAccess getAccess() { return loader -> false; }

    @Override
    protected Class<?> lookupClass(String name, boolean resolve, ConfiguredPluginClassLoader current) throws ClassNotFoundException {
        return current.loadClass(name, resolve, false, libraryClassloaderPredicate.test(current));
    }

    public PluginClassLoader getPluginClassLoader() { return pluginClassLoader; }

    @Override
    public String toString() {
        return "SpigotPluginClassLoaderGroup{libraryClassloaderPredicate=" + libraryClassloaderPredicate + ", classloaders=" + classloaders + "}";
    }
}
