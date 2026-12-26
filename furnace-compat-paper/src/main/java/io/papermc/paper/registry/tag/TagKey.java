package io.papermc.paper.registry.tag;

import io.papermc.paper.registry.TypedKey; // api-copy:import
import net.kyori.adventure.key.KeyPattern; // api-copy:import
import org.jetbrains.annotations.Contract; // api-copy:import
import io.papermc.paper.registry.RegistryKey;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 태그 키(레지스트리 + 태그 이름). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface TagKey<T> extends Keyed permits TagKeyImpl {

    static <T> TagKey<T> create(final RegistryKey<T> registryKey, final Key key) {
        return new TagKeyImpl<>(registryKey, key);
    }

    RegistryKey<T> registryKey();

    /**
     * Creates a new tag key for a registry.
     *
     * @param registryKey the registry for the tag
     * @param key         the string version of a {@link Key} that will be passed to {@link Key#key(String)} for parsing.
     * @param <T>         the registry value type
     * @return a new tag key
     * @see Key#key(String)
     */
    @ApiStatus.Experimental
    static <T> TagKey<T> create(final RegistryKey<T> registryKey, @KeyPattern final String key) {
        return create(registryKey, Key.key(key));
    }
}
