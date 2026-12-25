package io.papermc.paper.plugin.entrypoint.classloader.group;

import io.papermc.paper.plugin.provider.classloader.ClassLoaderAccess;
import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import java.util.List;

/** Paper: 접근 규칙으로 정한 묶음(paper-plugin.yml 플러그인). */
public class StaticPluginClassLoaderGroup extends SimpleListPluginClassLoaderGroup {

    private final ClassLoaderAccess access;
    private final ConfiguredPluginClassLoader mainClassloaderHolder;

    public StaticPluginClassLoaderGroup(List<ConfiguredPluginClassLoader> classloaders, ClassLoaderAccess access, ConfiguredPluginClassLoader mainClassloaderHolder) {
        super(classloaders);
        this.access = access;
        this.mainClassloaderHolder = mainClassloaderHolder;
    }

    @Override
    public ClassLoaderAccess getAccess() { return access; }

    public ConfiguredPluginClassLoader getPluginClassloader() { return mainClassloaderHolder; }

    @Override
    public String toString() { return "StaticPluginClassLoaderGroup{access=" + access + ", classloaders=" + classloaders + "}"; }
}
