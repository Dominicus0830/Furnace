package io.papermc.paper.plugin.provider.classloader;

import org.bukkit.plugin.java.PluginClassLoader;

/** Paper: 플러그인 로더 묶음의 보관소. */
public interface PaperClassLoaderStorage {

    static PaperClassLoaderStorage instance() { return PaperClassLoaderStorageAccess.INSTANCE; }

    PluginClassLoaderGroup registerSpigotGroup(PluginClassLoader pluginClassLoader);

    PluginClassLoaderGroup registerOpenGroup(ConfiguredPluginClassLoader classLoader);

    PluginClassLoaderGroup registerAccessBackedGroup(ConfiguredPluginClassLoader classLoader, ClassLoaderAccess access);

    void unregisterClassloader(ConfiguredPluginClassLoader configuredPluginClassLoader);

    boolean registerUnsafePlugin(ConfiguredPluginClassLoader pluginLoader);
}
