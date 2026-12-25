package io.papermc.paper.registry;

import net.kyori.adventure.key.Key;

record TypedKeyImpl<T>(Key key, RegistryKey<T> registryKey) implements TypedKey<T> {

    @Override
    public String namespace() { return this.key.namespace(); }

    @Override
    public String value() { return this.key.value(); }

    @Override
    public String asString() { return this.key.asString(); }
}
