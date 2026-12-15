package io.papermc.paper.registry.set;

import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import java.util.Arrays;
import org.bukkit.Keyed;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 원소 모음의 바탕. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface RegistrySet<T> permits RegistryKeySet, RegistryValueSet {

    /** 값으로 키 모음을 만든다(값이 레지스트리에 없으면 IllegalArgumentException). */
    @SuppressWarnings("unchecked")
    static <T extends Keyed> RegistryKeySet<T> keySetFromValues(final RegistryKey<T> registryKey, final Iterable<? extends T> values) {
        return RegistryKeySetImpl.create(registryKey, values);
    }

    @SafeVarargs
    static <T extends Keyed> RegistryKeySet<T> keySet(final RegistryKey<T> registryKey, final TypedKey<T>... typedKeys) {
        return keySet(registryKey, Arrays.asList(typedKeys));
    }

    static <T extends Keyed> RegistryKeySet<T> keySet(final RegistryKey<T> registryKey, final Iterable<TypedKey<T>> typedKeys) {
        return new RegistryKeySetImpl<>(registryKey, com.google.common.collect.Lists.newArrayList(typedKeys));
    }

    RegistryKey<T> registryKey();

    int size();

    default boolean isEmpty() { return size() == 0; }
}
