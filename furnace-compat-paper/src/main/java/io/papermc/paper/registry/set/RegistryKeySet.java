package io.papermc.paper.registry.set;

import io.papermc.paper.registry.TypedKey;
import java.util.Collection;
import java.util.Iterator;
import org.bukkit.Keyed;
import org.bukkit.Registry;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 원소 키 모음. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public non-sealed interface RegistryKeySet<T extends Keyed> extends Iterable<TypedKey<T>>, RegistrySet<T> {

    @Override
    default int size() { return values().size(); }

    Collection<TypedKey<T>> values();

    /** 레지스트리에서 값으로 풀어낸다(없는 키가 있으면 IllegalStateException). */
    Collection<T> resolve(Registry<T> registry);

    boolean contains(TypedKey<T> valueKey);

    @Override
    default Iterator<TypedKey<T>> iterator() { return values().iterator(); }
}
