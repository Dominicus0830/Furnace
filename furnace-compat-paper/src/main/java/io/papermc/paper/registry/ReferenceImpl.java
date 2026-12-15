package io.papermc.paper.registry;

import java.util.NoSuchElementException;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

record ReferenceImpl<T extends Keyed>(Registry<T> registry, NamespacedKey key) implements Reference<T> {

    @Override
    public T value() {
        final T value = this.registry.get(this.key);
        if (value == null) throw new NoSuchElementException("No such value with key " + this.key);
        return value;
    }

    @Override
    public T valueOrNull() { return this.registry.get(this.key); }

    @Override
    public NamespacedKey getKey() { return this.key; }
}
