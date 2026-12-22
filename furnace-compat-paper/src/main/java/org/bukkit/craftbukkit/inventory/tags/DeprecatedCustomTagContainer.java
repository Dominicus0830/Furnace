package org.bukkit.craftbukkit.inventory.tags;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.meta.tags.CustomItemTagContainer;
import org.bukkit.inventory.meta.tags.ItemTagAdapterContext;
import org.bukkit.inventory.meta.tags.ItemTagType;
import org.bukkit.persistence.PersistentDataContainer;

/** 옛 CustomItemTagContainer API 를 영속 데이터 컨테이너에 잇는다(Paper 와 같은 이름). */
@SuppressWarnings("deprecation")
public final class DeprecatedCustomTagContainer implements CustomItemTagContainer {

    final PersistentDataContainer wrapped;

    public DeprecatedCustomTagContainer(PersistentDataContainer wrapped) { this.wrapped = wrapped; }

    @Override
    public <T, Z> void setCustomTag(NamespacedKey key, ItemTagType<T, Z> type, Z value) {
        wrapped.set(key, new DeprecatedItemTagType<>(type), value);
    }

    @Override
    public <T, Z> boolean hasCustomTag(NamespacedKey key, ItemTagType<T, Z> type) {
        return wrapped.has(key, new DeprecatedItemTagType<>(type));
    }

    @Override
    public <T, Z> Z getCustomTag(NamespacedKey key, ItemTagType<T, Z> type) {
        return wrapped.get(key, new DeprecatedItemTagType<>(type));
    }

    @Override
    public void removeCustomTag(NamespacedKey key) { wrapped.remove(key); }

    @Override
    public boolean isEmpty() { return wrapped.isEmpty(); }

    @Override
    public ItemTagAdapterContext getAdapterContext() {
        return () -> new DeprecatedCustomTagContainer(wrapped.getAdapterContext().newPersistentDataContainer());
    }
}
