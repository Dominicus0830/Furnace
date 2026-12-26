package org.domi.furnace.compat.paper;

import java.lang.reflect.InvocationTargetException;
import java.util.Map;
import org.bukkit.inventory.meta.ItemMeta;

/** 시험용: 설정 파일의 {@code ==: ItemMeta} 를 되읽는 CraftMetaItem.SerializableMeta(Paper 1.20.1 은 패키지 전용 클래스 안에 있다) 를 부른다. */
final class SerializableMeta {

    private SerializableMeta() {}

    static ItemMeta deserialize(Map<String, Object> map) throws Throwable {
        var m = Class.forName("org.bukkit.craftbukkit.inventory.CraftMetaItem$SerializableMeta").getDeclaredMethod("deserialize", Map.class);
        m.setAccessible(true);
        try {
            return (ItemMeta) m.invoke(null, map);
        } catch (InvocationTargetException e) {
            throw e.getCause();
        }
    }
}
