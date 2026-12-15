package io.papermc.paper.registry.tag;

import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;

record TagKeyImpl<T>(RegistryKey<T> registryKey, Key key) implements TagKey<T> {

    @Override
    public String toString() { return "TagKey{" + this.key + " (" + this.registryKey + ")}"; }
}
