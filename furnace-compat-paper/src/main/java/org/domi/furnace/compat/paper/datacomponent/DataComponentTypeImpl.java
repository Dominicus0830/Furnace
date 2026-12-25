// DataComponentTypes 상수 하나. 저장 꼴 변환은 ComponentCodecTable 에서 필요할 때 찾는다.
package org.domi.furnace.compat.paper.datacomponent;

import io.papermc.paper.datacomponent.DataComponentType;
import org.bukkit.NamespacedKey;

abstract sealed class DataComponentTypeImpl implements DataComponentType {
    private final NamespacedKey key;

    private DataComponentTypeImpl(String id) { this.key = NamespacedKey.minecraft(id); }

    @Override
    public NamespacedKey getKey() { return key; }

    /** 저장하지 않는(transient) 종류는 map_post_processing 뿐이다(Paper 가 내놓는 59종 가운데). */
    @Override
    public boolean isPersistent() { return !key.getKey().equals("map_post_processing"); }

    String id() { return key.toString(); }

    @Override
    public String toString() { return key.toString(); }

    static final class ValuedImpl<T> extends DataComponentTypeImpl implements DataComponentType.Valued<T> {
        ValuedImpl(String id) { super(id); }
    }

    static final class NonValuedImpl extends DataComponentTypeImpl implements DataComponentType.NonValued {
        NonValuedImpl(String id) { super(id); }
    }
}
