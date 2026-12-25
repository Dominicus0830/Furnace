// 바닐라 컴포넌트 id ↔ DataComponentType 객체. 키마다 한 객체다. Registry.DATA_COMPONENT_TYPE 의 몸통이기도 하다.
package org.domi.furnace.compat.paper.datacomponent;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;

public final class DataComponentTypeRegistry implements Registry<DataComponentType> {

    private static final Map<String, DataComponentType> BY_ID = new LinkedHashMap<>();

    /** DataComponentTypes 의 초기화에서만 부른다. */
    public static <T> DataComponentType.Valued<T> valued(String id) {
        var t = new DataComponentTypeImpl.ValuedImpl<T>(id);
        BY_ID.put("minecraft:" + id, t);
        return t;
    }

    /** DataComponentTypes 의 초기화에서만 부른다. */
    public static DataComponentType.NonValued nonValued(String id) {
        var t = new DataComponentTypeImpl.NonValuedImpl(id);
        BY_ID.put("minecraft:" + id, t);
        return t;
    }

    private static Map<String, DataComponentType> all() {
        // 상수 클래스를 초기화해야 표가 찬다
        java.util.Objects.requireNonNull(DataComponentTypes.MAX_STACK_SIZE);
        return BY_ID;
    }

    /** 모르는 id(또는 API 가 내놓지 않는 종류)면 null. */
    static DataComponentType byId(String id) { return all().get(id); }

    @Override
    public DataComponentType get(NamespacedKey key) { return key == null ? null : byId(key.toString()); }

    @Override
    public Stream<DataComponentType> stream() { return all().values().stream(); }

    @Override
    public Iterator<DataComponentType> iterator() { return all().values().iterator(); }

    @Override
    public String toString() { return "Registry[DataComponentType]"; }
}
