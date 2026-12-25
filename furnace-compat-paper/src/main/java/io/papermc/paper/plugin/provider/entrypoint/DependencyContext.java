package io.papermc.paper.plugin.provider.entrypoint;

import io.papermc.paper.plugin.configuration.PluginMeta;

/** Paper: 플러그인끼리의 의존 관계 묻기. */
public interface DependencyContext {

    boolean isTransitiveDependency(PluginMeta plugin, PluginMeta depend);

    boolean hasDependency(String pluginIdentifier);
}
