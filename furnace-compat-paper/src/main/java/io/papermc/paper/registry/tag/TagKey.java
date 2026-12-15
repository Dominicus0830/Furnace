package io.papermc.paper.registry.tag;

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
}
