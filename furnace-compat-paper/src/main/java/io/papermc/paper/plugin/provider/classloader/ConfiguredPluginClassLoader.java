package io.papermc.paper.plugin.provider.classloader;

import io.papermc.paper.plugin.configuration.PluginMeta;
import java.io.Closeable;
import org.bukkit.plugin.java.JavaPlugin;

/** Paper: 플러그인 설명을 가진 클래스로더. 모든 Bukkit·Paper 플러그인의 로더가 이것이다. */
public interface ConfiguredPluginClassLoader extends Closeable {

    PluginMeta getConfiguration();

    /**
     * @param checkGlobal    false 면 이 플러그인 자신의 클래스만 준다(부모·다른 플러그인은 보지 않는다)
     * @param checkLibraries 플러그인이 받은 라이브러리 jar 도 볼 것인가
     */
    Class<?> loadClass(String name, boolean resolve, boolean checkGlobal, boolean checkLibraries) throws ClassNotFoundException;

    void init(JavaPlugin plugin);

    JavaPlugin getPlugin();

    PluginClassLoaderGroup getGroup();
}
