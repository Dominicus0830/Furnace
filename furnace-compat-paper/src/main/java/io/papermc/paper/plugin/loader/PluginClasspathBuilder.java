package io.papermc.paper.plugin.loader;

import io.papermc.paper.plugin.bootstrap.PluginProviderContext;
import io.papermc.paper.plugin.loader.library.ClassPathLibrary;

/** Paper API: {@link PluginLoader#classloader} 가 플러그인 클래스패스에 라이브러리를 더하는 창구. */
public interface PluginClasspathBuilder {

    PluginClasspathBuilder addLibrary(ClassPathLibrary classPathLibrary);

    PluginProviderContext getContext();
}
