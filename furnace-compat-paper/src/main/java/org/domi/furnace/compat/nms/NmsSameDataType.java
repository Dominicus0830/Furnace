package org.domi.furnace.compat.nms;

import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataType;

/** 바꾸지 않고 그대로 담는 저장 데이터 종류(기본 종류 = 담는 종류). */
public record NmsSameDataType<T>(Class<T> kind) implements PersistentDataType<T, T> {

    @Override
    public Class<T> getPrimitiveType() { return kind; }

    @Override
    public Class<T> getComplexType() { return kind; }

    @Override
    public T toPrimitive(T value, PersistentDataAdapterContext context) { return value; }

    @Override
    public T fromPrimitive(T value, PersistentDataAdapterContext context) { return value; }
}
