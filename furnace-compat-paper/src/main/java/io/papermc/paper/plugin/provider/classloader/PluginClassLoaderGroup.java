package io.papermc.paper.plugin.provider.classloader;

/** Paper: 서로의 클래스를 볼 수 있는 플러그인 로더 묶음. */
public interface PluginClassLoaderGroup {

    /** 없으면 null. */
    Class<?> getClassByName(String name, boolean resolve, ConfiguredPluginClassLoader requester);

    void remove(ConfiguredPluginClassLoader configuredPluginClassLoader);

    void add(ConfiguredPluginClassLoader configuredPluginClassLoader);

    ClassLoaderAccess getAccess();
}
