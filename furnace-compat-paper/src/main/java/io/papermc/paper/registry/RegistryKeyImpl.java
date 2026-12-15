package io.papermc.paper.registry;

import com.google.common.collect.Sets;
import java.util.Set;
import net.kyori.adventure.key.Key;

/** Paper RegistryKeyImpl: 레지스트리 키 하나는 한 객체다(같음은 정체 비교). */
record RegistryKeyImpl<T>(Key key) implements RegistryKey<T> {

    static final Set<RegistryKey<?>> REGISTRY_KEYS = Sets.newIdentityHashSet();

    @Override
    public boolean equals(final Object obj) { return this == obj; }

    @Override
    public int hashCode() { return System.identityHashCode(this); }

    static <T> RegistryKey<T> create(final String name) {
        final RegistryKey<T> key = createInternal(name);
        REGISTRY_KEYS.add(key);
        return key;
    }

    static <T> RegistryKey<T> createInternal(final String name) {
        return new RegistryKeyImpl<>(Key.key("minecraft", name));
    }
}
