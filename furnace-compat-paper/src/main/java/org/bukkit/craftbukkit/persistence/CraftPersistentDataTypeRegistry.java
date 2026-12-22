package org.bukkit.craftbukkit.persistence;

import java.util.List;
import net.minecraft.nbt.Tag;
import org.bukkit.NamespacedKey;
import org.bukkit.persistence.ListPersistentDataType;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataType;

/**
 * Paper CraftPersistentDataTypeRegistry — 기본 종류의 값과 NBT 태그를 서로 바꾼다. 플러그인은 {@code new CraftPersistentDataContainer(registry)} 로
 * 빈 묶음을 만들려고 하나 만들거나, 값 하나를 태그로 바꾸려고 부른다. 변환 규칙은 영속 데이터 묶음 것 하나뿐이라, 묶음 하나에 넣었다 꺼내는 것으로 한다.
 */
public final class CraftPersistentDataTypeRegistry {

    private static final NamespacedKey SLOT = new NamespacedKey("furnace", "value");

    public CraftPersistentDataTypeRegistry() {}

    /** 기본 값을 태그로. 저장할 수 없는 종류는 IllegalArgumentException. */
    public <T> Tag wrap(PersistentDataType<T, ?> type, T value) {
        CraftPersistentDataContainer one = new CraftPersistentDataContainer(this);
        one.set(SLOT, primitive(type), value);
        return one.getTag(SLOT.toString());
    }

    /** 그 태그가 이 종류의 값인가. */
    public <T> boolean isInstanceOf(PersistentDataType<T, ?> type, Tag tag) { return holding(tag).has(SLOT, primitive(type)); }

    /** 태그에서 기본 값을 꺼낸다. 종류가 다르면 IllegalArgumentException. */
    public <T> T extract(PersistentDataType<T, ?> type, Tag tag) throws ClassCastException, IllegalArgumentException {
        CraftPersistentDataContainer one = holding(tag);
        if (!one.has(SLOT, primitive(type))) {
            throw new IllegalArgumentException("The found tag instance (" + tag.getClass().getSimpleName() + ") cannot store " + type.getPrimitiveType().getSimpleName());
        }
        return one.get(SLOT, primitive(type));
    }

    private CraftPersistentDataContainer holding(Tag tag) {
        CraftPersistentDataContainer one = new CraftPersistentDataContainer(this);
        one.put(SLOT.toString(), tag);
        return one;
    }

    /** 사용자 변환을 뺀 같은 기본 종류(목록은 원소의 기본 종류의 목록). */
    @SuppressWarnings("unchecked")
    private static <T> PersistentDataType<T, T> primitive(PersistentDataType<T, ?> type) {
        if (type instanceof ListPersistentDataType<?, ?> l) {
            return (PersistentDataType<T, T>) (PersistentDataType<?, ?>) PersistentDataType.LIST.listTypeFrom(primitive(l.elementType()));
        }
        if (List.class.isAssignableFrom(type.getPrimitiveType())) throw new IllegalArgumentException("list types must be created with PersistentDataType.LIST: " + type);
        return new Same<>(type.getPrimitiveType());
    }

    private record Same<T>(Class<T> kind) implements PersistentDataType<T, T> {

        @Override
        public Class<T> getPrimitiveType() { return kind; }

        @Override
        public Class<T> getComplexType() { return kind; }

        @Override
        public T toPrimitive(T value, PersistentDataAdapterContext context) { return value; }

        @Override
        public T fromPrimitive(T value, PersistentDataAdapterContext context) { return value; }
    }
}
