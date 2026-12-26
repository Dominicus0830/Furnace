// 호환 계층이 Furnace 영속 데이터 몸을 CraftPersistentDataContainer 로 감싸는 곳.
package org.domi.furnace.compat.paper;

import org.bukkit.persistence.PersistentDataContainer;

public final class PdcViews {

    private PdcViews() {}

    /** Furnace 몸(ItemPdc·LivePdc)을 플러그인이 받는 CraftPersistentDataContainer 로 감싼다(T-264 P2c-4, 생성자는 패키지 전용). */
    public static org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer craft(PersistentDataContainer body) { return CraftAccess.newPdc(body); }

    /** 바뀌었는지 기억하는 쪽(구조물 시작점). */
    public static org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer craftDirty(PersistentDataContainer body) { return CraftAccess.newDirtyPdc(body); }

    private static final org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry LOOSE = new org.bukkit.craftbukkit.persistence.CraftPersistentDataTypeRegistry();

    /** 서버와 이어지지 않은 메모리 묶음(플러그인이 직접 만든 청크). */
    public static org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer looseDirty() {
        return new org.bukkit.craftbukkit.persistence.DirtyCraftPersistentDataContainer(LOOSE);
    }

    /** 감싼 Furnace 몸. */
    public static PersistentDataContainer body(org.bukkit.craftbukkit.persistence.CraftPersistentDataContainer c) { return CraftAccess.pdcBody(c); }
}
