package io.papermc.paper.registry.set;

import com.google.common.base.Preconditions;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import io.papermc.paper.registry.TypedKey;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

record RegistryKeySetImpl<T extends Keyed>(RegistryKey<T> registryKey, List<TypedKey<T>> values) implements RegistryKeySet<T> {

    RegistryKeySetImpl {
        values = List.copyOf(values);
    }

    static <T extends Keyed> RegistryKeySet<T> create(final RegistryKey<T> registryKey, final Iterable<? extends T> values) {
        final Registry<T> registry = RegistryAccess.registryAccess().getRegistry(registryKey);
        final List<TypedKey<T>> keys = new ArrayList<>();
        for (final T value : values) {
            Preconditions.checkArgument(registry.getKey(value) != null, "%s does not have a key in %s", value, registry);
            keys.add(TypedKey.create(registryKey, registry.getKey(value)));
        }
        return new RegistryKeySetImpl<>(registryKey, keys);
    }

    @Override
    public boolean contains(final TypedKey<T> valueKey) { return this.values.contains(valueKey); }

    @Override
    public Collection<T> resolve(final Registry<T> registry) {
        final List<T> resolved = new ArrayList<>(this.values.size());
        for (final TypedKey<T> key : this.values) {
            final T value = registry.get(new NamespacedKey(key.key().namespace(), key.key().value()));
            Preconditions.checkState(value != null, "No such value with key %s", key);
            resolved.add(value);
        }
        return Collections.unmodifiableList(resolved);
    }
}
