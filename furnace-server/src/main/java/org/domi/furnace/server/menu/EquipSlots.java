// 바닐라 LivingEntity.getEquipmentSlotForItem 의 플레이어 몫: 아이템이 가는 장비 칸(equippable 컴포넌트).
package org.domi.furnace.server.menu;

import org.domi.furnace.server.entity.EquipmentSlot;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.item.Equippable;

public final class EquipSlots {
    private EquipSlots() { }

    /** 장비가 아니거나 플레이어가 못 쓰는 칸(몸통)이면 MAINHAND. */
    public static EquipSlot forItem(ItemStack stack) {
        EquipmentSlot slot = Equippable.slotOf(stack);
        return slot == null || slot == EquipmentSlot.BODY ? EquipSlot.MAINHAND : EquipSlot.valueOf(slot.name());
    }
}
