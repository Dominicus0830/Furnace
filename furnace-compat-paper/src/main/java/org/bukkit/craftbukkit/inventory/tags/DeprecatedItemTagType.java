package org.bukkit.craftbukkit.inventory.tags;

import org.bukkit.inventory.meta.tags.CustomItemTagContainer;
import org.bukkit.inventory.meta.tags.ItemTagType;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

/** 옛 형식 ↔ 영속 데이터 형식. 안에 든 컨테이너(TAG_CONTAINER)는 양쪽 컨테이너 형을 바꿔 준다. */
@SuppressWarnings("deprecation")
public final class DeprecatedItemTagType<T, Z> implements PersistentDataType<Object, Z> {

    private final ItemTagType<T, Z> type;

    public DeprecatedItemTagType(ItemTagType<T, Z> type) { this.type = type; }

    @Override
    @SuppressWarnings("unchecked")
    public Class<Object> getPrimitiveType() {
        Class<?> c = type.getPrimitiveType();
        return (Class<Object>) (c == CustomItemTagContainer.class ? PersistentDataContainer.class : c);
    }

    @Override
    public Class<Z> getComplexType() { return type.getComplexType(); }

    @Override
    public Object toPrimitive(Z complex, org.bukkit.persistence.PersistentDataAdapterContext context) {
        Object out = type.toPrimitive(complex, () -> new DeprecatedCustomTagContainer(context.newPersistentDataContainer()));
        return out instanceof DeprecatedCustomTagContainer c ? c.wrapped : out;
    }

    @Override
    @SuppressWarnings("unchecked")
    public Z fromPrimitive(Object primitive, org.bukkit.persistence.PersistentDataAdapterContext context) {
        Object in = primitive instanceof PersistentDataContainer c ? new DeprecatedCustomTagContainer(c) : primitive;
        return type.fromPrimitive((T) in, () -> new DeprecatedCustomTagContainer(context.newPersistentDataContainer()));
    }
}
