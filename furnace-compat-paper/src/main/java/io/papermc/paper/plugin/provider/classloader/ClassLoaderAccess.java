package io.papermc.paper.plugin.provider.classloader;

/** Paper: 이 묶음이 그 로더의 클래스를 볼 수 있는가. */
public interface ClassLoaderAccess {

    boolean canAccess(ConfiguredPluginClassLoader classLoader);
}
