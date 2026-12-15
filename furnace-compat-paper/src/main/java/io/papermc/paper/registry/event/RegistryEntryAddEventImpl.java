package io.papermc.paper.registry.event;

import io.papermc.paper.registry.RegistryBuilder;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import io.papermc.paper.registry.set.NamedRegistryKeySetImpl;
import io.papermc.paper.registry.tag.Tag;
import io.papermc.paper.registry.tag.TagKey;
import org.bukkit.Keyed;

/** Paper RegistryEntryAddEventImpl. */
public record RegistryEntryAddEventImpl<T, B extends RegistryBuilder<T>>(TypedKey<T> key, B builder, RegistryKey<T> registryKey) implements RegistryEntryAddEvent<T, B> {

    @Override
    public <V extends Keyed> Tag<V> getOrCreateTag(final TagKey<V> tagKey) { return new NamedRegistryKeySetImpl<>(tagKey); }
}
