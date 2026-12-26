package io.papermc.paper.registry;

import net.kyori.adventure.key.KeyPattern; // api-copy:import
import net.kyori.adventure.key.Keyed; // api-copy:import
import net.kyori.adventure.key.Key;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 하나의 항목 키(어느 레지스트리인지 함께 든다). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface TypedKey<T> extends Key permits TypedKeyImpl {

    @Override
    Key key();

    RegistryKey<T> registryKey();

    static <T> TypedKey<T> create(final RegistryKey<T> registryKey, final Key key) {
        return new TypedKeyImpl<>(key, registryKey);
    }

    /**
     * Create a typed key from a string and a registry key.
     *
     * @param registryKey the registry this key is for
     * @param key         the string version of a {@link Key} that will be passed to {@link Key#key(String)} for parsing.
     * @param <T>         value type
     * @return a new key for the value key and registry key
     * @see Key#key(String)
     */
    static <T> TypedKey<T> create(final RegistryKey<T> registryKey, @KeyPattern final String key) {
        return create(registryKey, Key.key(key));
    }
}
