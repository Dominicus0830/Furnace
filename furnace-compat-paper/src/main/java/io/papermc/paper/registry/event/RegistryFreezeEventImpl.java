package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.set.NamedRegistryKeySetImpl;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.Keyed;

/** Paper RegistryFreezeEventImpl. */
public record RegistryFreezeEventImpl<T, B extends RegistryBuilder<T>>(RegistryKey<T> registryKey, WritableRegistry<T, B> registry) implements RegistryFreezeEvent<T, B>, RegistryComposeEvent<T, B> {

    @Override
    public <V extends Keyed> Tag<V> getOrCreateTag(final TagKey<V> tagKey) { return new NamedRegistryKeySetImpl<>(tagKey); }
}
