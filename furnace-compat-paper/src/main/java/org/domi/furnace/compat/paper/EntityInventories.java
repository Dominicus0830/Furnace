// 엔티티가 가진 칸(주민 소지품 …)을 Bukkit 인벤토리로 감싼다. Paper 처럼 주인은 그 엔티티, 위치는 늘 엔티티의 지금 위치.
package org.domi.furnace.compat.paper;

import org.bukkit.craftbukkit.inventory.CraftInventory;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;

public final class EntityInventories {

    private EntityInventories() {}

    /** 엔티티의 칸. 칸이 없는 엔티티면 IllegalStateException. 읽기·쓰기는 그 엔티티를 가진 region 스레드 규칙(Owned)을 따른다. */
    public static <E extends org.bukkit.entity.Entity & InventoryHolder> CraftInventory of(E owner, org.domi.furnace.api.entity.Entity handle) {
        var inv = handle.containerNow().orElseThrow(() -> new IllegalStateException("entity has no inventory: " + owner.getType()));
        return new CraftInventory(inv, InventoryType.CHEST, () -> owner) {
            @Override
            public org.bukkit.Location getLocation() { return owner.getLocation(); }
        };
    }
}
