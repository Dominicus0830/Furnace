package io.papermc.paper.plugin.entrypoint.classloader.group;

import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Paper: 목록 순서대로 찾는 묶음. 묻는 플러그인 자신을 먼저 본다. */
public abstract class SimpleListPluginClassLoaderGroup implements PluginClassLoaderGroup {

    private static final boolean DISABLE_CLASS_PRIORITIZATION = Boolean.getBoolean("Paper.DisableClassPrioritization");

    protected final List<ConfiguredPluginClassLoader> classloaders;

    protected SimpleListPluginClassLoaderGroup() { this(new CopyOnWriteArrayList<>()); }

    protected SimpleListPluginClassLoaderGroup(List<ConfiguredPluginClassLoader> classloaders) { this.classloaders = classloaders; }

    @Override
    public Class<?> getClassByName(String name, boolean resolve, ConfiguredPluginClassLoader requester) {
        if (!DISABLE_CLASS_PRIORITIZATION) {
            Class<?> own = tryLookup(name, false, requester);
            if (own != null) return own;
        }
        for (ConfiguredPluginClassLoader loader : classloaders) {
            Class<?> c = tryLookup(name, resolve, loader);
            if (c != null) return c;
        }
        return null;
    }

    private Class<?> tryLookup(String name, boolean resolve, ConfiguredPluginClassLoader loader) {
        try {
            return lookupClass(name, resolve, loader);
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    protected Class<?> lookupClass(String name, boolean resolve, ConfiguredPluginClassLoader current) throws ClassNotFoundException {
        return current.loadClass(name, resolve, false, true);
    }

    @Override
    public void remove(ConfiguredPluginClassLoader configuredPluginClassLoader) { classloaders.remove(configuredPluginClassLoader); }

    @Override
    public void add(ConfiguredPluginClassLoader configuredPluginClassLoader) { classloaders.add(configuredPluginClassLoader); }

    public List<ConfiguredPluginClassLoader> getClassLoaders() { return classloaders; }

    @Override
    public String toString() { return "SimpleListPluginClassLoaderGroup{classloaders=" + classloaders + "}"; }
}
