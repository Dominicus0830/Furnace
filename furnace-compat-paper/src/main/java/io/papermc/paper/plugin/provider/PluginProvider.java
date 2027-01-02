package io.papermc.paper.plugin.provider;

import io.papermc.paper.plugin.configuration.PluginMeta;

/** Paper PluginProvider: 플러그인 하나를 만드는 쪽. */
public interface PluginProvider<T> {
    PluginMeta getMeta();
}
