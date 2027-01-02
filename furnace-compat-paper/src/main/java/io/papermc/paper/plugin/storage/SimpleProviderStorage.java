package io.papermc.paper.plugin.storage;

import io.papermc.paper.plugin.provider.PluginProvider;
import java.util.ArrayList;
import java.util.List;

/** Paper SimpleProviderStorage. */
public abstract class SimpleProviderStorage<T> implements ProviderStorage<T> {
    protected final List<PluginProvider<T>> providers = new ArrayList<>();

    @Override
    public Iterable<PluginProvider<T>> getRegisteredProviders() { return providers; }
}
