// 엔티티가 가진 칸(주민 소지품 …)을 Bukkit 인벤토리로 감싼다. Paper 처럼 주인은 그 엔티티, 위치는 늘 엔티티의 지금 위치.
package org.domi.furnace.compat.paper;

import org.bukkit.craftbukkit.inventory.CraftInventory;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryHolder;

public final class EntityInventories {

    private EntityInventories() {}

    /** 엔티티의 칸. 칸이 없는 엔티티면 IllegalStateException. 읽기·쓰기는 그 엔티티를 가진 region 스레드 규칙(Owned)을 따른다. */
    public static <E extends org.bukkit.entity.Entity & InventoryHolder> CraftInventory of(E owner, org.domi.furnace.api.entity.Entity handle) {
        return of(owner, handle, InventoryType.CHEST);
    }

    /** 위와 같되 인벤토리 종류를 정한다(호퍼 수레는 HOPPER). */
    public static <E extends org.bukkit.entity.Entity & InventoryHolder> CraftInventory of(E owner, org.domi.furnace.api.entity.Entity handle, InventoryType type) {
        var inv = handle.containerNow().orElseThrow(() -> new IllegalStateException("entity has no inventory: " + owner.getType()));
        return new CraftInventory(inv, type, () -> owner) {
            @Override
            public org.bukkit.Location getLocation() { return owner.getLocation(); }
        };
    }

    /** 안장이 있는 말 계열(낙타·스켈레톤 말 등)의 인벤토리: 0 안장, 1 몸통 갑옷, 2.. 상자 칸. */
    public static <E extends org.bukkit.entity.Entity & InventoryHolder> org.bukkit.craftbukkit.inventory.CraftSaddledInventory abstractHorse(E owner, org.domi.furnace.api.entity.Entity handle) {
        return new org.bukkit.craftbukkit.inventory.CraftSaddledInventory(horseHandle(owner, handle), () -> owner) {
            @Override
            public org.bukkit.Location getLocation() { return owner.getLocation(); }
        };
    }

    /** 말(Horse)의 인벤토리. */
    public static <E extends org.bukkit.entity.Entity & InventoryHolder> org.bukkit.craftbukkit.inventory.CraftInventoryHorse horse(E owner, org.domi.furnace.api.entity.Entity handle) {
        return new org.bukkit.craftbukkit.inventory.CraftInventoryHorse(horseHandle(owner, handle), () -> owner) {
            @Override
            public org.bukkit.Location getLocation() { return owner.getLocation(); }
        };
    }

    /** 라마의 인벤토리. */
    public static <E extends org.bukkit.entity.Entity & InventoryHolder> org.bukkit.craftbukkit.inventory.CraftInventoryLlama llama(E owner, org.domi.furnace.api.entity.Entity handle) {
        return new org.bukkit.craftbukkit.inventory.CraftInventoryLlama(horseHandle(owner, handle), () -> owner) {
            @Override
            public org.bukkit.Location getLocation() { return owner.getLocation(); }
        };
    }

    private static org.domi.furnace.api.inventory.Inventory horseHandle(org.bukkit.entity.Entity owner, org.domi.furnace.api.entity.Entity handle) {
        return handle.containerNow().orElseThrow(() -> new IllegalStateException("entity has no inventory: " + owner.getType()));
    }
}
