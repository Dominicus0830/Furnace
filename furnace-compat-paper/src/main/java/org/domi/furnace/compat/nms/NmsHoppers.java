package org.domi.furnace.compat.nms;

import net.minecraft.world.Container;
import org.bukkit.craftbukkit.inventory.CraftInventory;
import org.bukkit.craftbukkit.inventory.CraftInventoryDoubleChest;
import org.bukkit.inventory.Inventory;
import org.domi.furnace.compat.nms.link.LinkTarget;

/** 깔때기 몸통이 이벤트에 보일 인벤토리를 만드는 자리(Paper {@code HopperBlockEntity#getInventory}). 나머지 깔때기 몸통은 Paper 복사를 쓴다. */
public final class NmsHoppers {
    private NmsHoppers() {}

    /** 큰 상자는 두 반쪽을 이은 것, 주인이 있으면 주인의 인벤토리, 없으면(플러그인이 만든 용기) 감싼 것. */
    @LinkTarget(check = "api")
    public static Inventory inventory(Container container) {
        // CompoundContainer 는 생성되는 껍데기라 여기서 이름을 적어 컴파일할 수 없다 — 두 반쪽 필드만 읽는다
        if (container.getClass().getName().equals("net.minecraft.world.CompoundContainer")) {
            return CraftInventoryDoubleChest.of(new CraftInventory(half(container, "container1")), new CraftInventory(half(container, "container2")));
        }
        org.bukkit.inventory.InventoryHolder owner = container.getOwner();
        return owner != null ? owner.getInventory() : new CraftInventory(container);
    }

    private static Container half(Container compound, String field) {
        try {
            return (Container) compound.getClass().getField(field).get(compound);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
