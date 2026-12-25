package org.domi.furnace.compat.paper;

import io.papermc.paper.plugin.provider.classloader.ConfiguredPluginClassLoader;
import io.papermc.paper.plugin.provider.classloader.PaperClassLoaderStorage;
import io.papermc.paper.plugin.entrypoint.classloader.group.PaperPluginClassLoaderStorage;
import org.domi.furnace.api.plugin.PluginJarLoader;

/** 플러그인이 스스로 만들어 Paper 의 로더 보관소에 올린 로더에서 클래스를 찾는다(서버가 만든 로더는 서버가 이미 훑었다). */
public final class ForeignLoaders {

    private ForeignLoaders() {}

    public static Class<?> find(String name) {
        for (ConfiguredPluginClassLoader l : ((PaperPluginClassLoaderStorage) PaperClassLoaderStorage.instance()).getGlobalGroup().getClassLoaders()) {
            if (l instanceof PluginJarLoader) continue;
            try {
                return l.loadClass(name, false, false, true);
            } catch (ClassNotFoundException e) {
                // 다음 로더
            }
        }
        return null;
    }
}
