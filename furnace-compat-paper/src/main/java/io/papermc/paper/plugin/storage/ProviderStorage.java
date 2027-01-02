package io.papermc.paper.plugin.storage;

import io.papermc.paper.plugin.provider.PluginProvider;

/** Paper ProviderStorage: 플러그인 제공자를 담는 곳. */
public interface ProviderStorage<T> {
    Iterable<PluginProvider<T>> getRegisteredProviders();
}
