package org.domi.furnace.compat.paper;

/** 설정 직렬화의 별칭 ItemMeta 가 쓰는 패키지 전용 Craft 클래스 이름. {@link CraftAccess} 를 초기화하지 않게 따로 둔다. */
public final class CraftAccessSerialization {

    private CraftAccessSerialization() {}

    public static Class<?> serializableMeta() {
        try {
            return Class.forName("org.bukkit.craftbukkit.inventory.CraftMetaItem$SerializableMeta", false, CraftAccessSerialization.class.getClassLoader());
        } catch (ClassNotFoundException missing) {
            throw new ExceptionInInitializerError(missing);
        }
    }
}
