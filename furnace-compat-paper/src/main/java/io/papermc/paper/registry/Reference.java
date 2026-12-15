package io.papermc.paper.registry;

import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 값을 늦게 풀어 쓰는 참조(키만 쥐고 있다가 value() 때 찾는다). */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public sealed interface Reference<T extends Keyed> extends Keyed permits ReferenceImpl {

    /** 값을 찾는다(없으면 NoSuchElementException). */
    T value();

    /** 값을 찾는다(없으면 null). */
    T valueOrNull();

    static <T extends Keyed> Reference<T> create(final Registry<T> registry, final NamespacedKey key) {
        return new ReferenceImpl<>(registry, key);
    }
}
