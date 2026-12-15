package io.papermc.paper.registry.set;

import java.util.Collection;
import java.util.Iterator;
import org.jetbrains.annotations.ApiStatus;

/** Paper API: 레지스트리 원소 값 모음. */
@ApiStatus.Experimental
@ApiStatus.NonExtendable
public non-sealed interface RegistryValueSet<T> extends Iterable<T>, RegistrySet<T> {

    @Override
    default int size() { return values().size(); }

    Collection<T> values();

    @Override
    default Iterator<T> iterator() { return values().iterator(); }
}
