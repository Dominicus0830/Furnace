package io.papermc.paper.plugin.entrypoint.classloader.group;

import io.papermc.paper.plugin.provider.classloader.ClassLoaderAccess;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.provider.classloader.PluginClassLoaderGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.plugin.java.PluginClassLoader;

/**
 * Paper 의 로더 묶음 보관소. 서버가 스스로 클래스를 찾을 때는 이것을 거치지 않는다(PluginJarLoader) — 플러그인이 다른 플러그인의 클래스를
 * 이 API 로 찾거나(Typewriter 의 확장 로더), 자기 로더를 올려 다른 플러그인에게 보이게 할 때 쓴다.
 */
public final class PaperPluginClassLoaderStorage implements PaperClassLoaderStorage {

    private final GlobalPluginClassLoaderGroup globalGroup = new GlobalPluginClassLoaderGroup();
    private final List<PluginClassLoaderGroup> groups = new CopyOnWriteArrayList<>();

    public PaperPluginClassLoaderStorage() { groups.add(globalGroup); }

    @Override
    public PluginClassLoaderGroup registerSpigotGroup(PluginClassLoader pluginClassLoader) {
        return registerGroup(pluginClassLoader, new SpigotPluginClassLoaderGroup(globalGroup,
                library -> pluginClassLoader.dependencyContext.isTransitiveDependency(pluginClassLoader.getConfiguration(), library.getConfiguration()), pluginClassLoader));
    }

    @Override
    public PluginClassLoaderGroup registerOpenGroup(ConfiguredPluginClassLoader classLoader) { return registerGroup(classLoader, globalGroup); }

    @Override
    public PluginClassLoaderGroup registerAccessBackedGroup(ConfiguredPluginClassLoader classLoader, ClassLoaderAccess access) {
        List<ConfiguredPluginClassLoader> visible = new ArrayList<>();
        for (ConfiguredPluginClassLoader c : globalGroup.getClassLoaders()) if (access.canAccess(c)) visible.add(c);
        return registerGroup(classLoader, new StaticPluginClassLoaderGroup(new CopyOnWriteArrayList<>(visible), access, classLoader));
    }

    /** 이 로더를 볼 수 있는 묶음 모두에 더하고, 자기 묶음을 올린다. */
    private PluginClassLoaderGroup registerGroup(ConfiguredPluginClassLoader classLoader, PluginClassLoaderGroup group) {
        for (PluginClassLoaderGroup g : groups) if (g.getAccess().canAccess(classLoader)) g.add(classLoader);
        PluginClassLoaderGroup locking = new LockingClassLoaderGroup(group);
        groups.add(locking);
        return locking;
    }

    @Override
    public void unregisterClassloader(ConfiguredPluginClassLoader configuredPluginClassLoader) {
        globalGroup.remove(configuredPluginClassLoader);
        groups.remove(configuredPluginClassLoader.getGroup());
        for (PluginClassLoaderGroup g : groups) g.remove(configuredPluginClassLoader);
    }

    @Override
    public boolean registerUnsafePlugin(ConfiguredPluginClassLoader pluginLoader) {
        if (globalGroup.getClassLoaders().contains(pluginLoader)) return false;
        globalGroup.add(pluginLoader);
        return true;
    }

    /** Paper 의 인터페이스에는 없지만 플러그인이 리플렉션으로 부른다(Typewriter). */
    public GlobalPluginClassLoaderGroup getGlobalGroup() { return globalGroup; }

    public List<PluginClassLoaderGroup> getGroups() { return groups; }
}
