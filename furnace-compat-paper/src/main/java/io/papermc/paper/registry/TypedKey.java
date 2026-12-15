package io.papermc.paper.registry;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.key.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 하나의 항목 키(어느 레지스트리인지 함께 든다). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface TypedKey<T> extends Keyed permits TypedKeyImpl {

    @Override
    Key key();

    RegistryKey<T> registryKey();

    static <T> TypedKey<T> create(final RegistryKey<T> registryKey, final Key key) {
        return new TypedKeyImpl<>(key, registryKey);
    }
}
