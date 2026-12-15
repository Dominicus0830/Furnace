package io.papermc.paper.plugin.loader;

/** Paper API: paper-plugin.yml 의 {@code loader}. 플러그인 클래스로더를 만들기 전에 클래스패스를 꾸민다. */
public interface PluginLoader {

    void classloader(PluginClasspathBuilder classpathBuilder);
}
