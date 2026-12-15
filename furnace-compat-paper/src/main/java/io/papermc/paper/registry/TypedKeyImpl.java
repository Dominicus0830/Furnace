package io.papermc.paper.registry;

import net.kyori.adventure.key.Key;

record TypedKeyImpl<T>(Key key, RegistryKey<T> registryKey) implements TypedKey<T> {
}
