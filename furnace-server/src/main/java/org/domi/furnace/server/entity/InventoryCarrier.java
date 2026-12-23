// 바닐라 InventoryCarrier: 아이템을 주워 담는 작은 가방을 가진 몹(알레이·피글린·마을 주민 등).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.nbt.NbtCompound;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.entity.npc.InventoryCarrier")
public interface InventoryCarrier {
    String INVENTORY_TAG = "Inventory";

    MobInventory getInventory();

    /** InventoryCarrier.pickUpItem: 원하는 아이템이고 가방에 들어가면 주워 담는다. */
    static void pickUpItem(Mob mob, InventoryCarrier carrier, ItemEntity itemEntity) {
        ItemStack stack = itemEntity.getItem();
        if (mob.wantsToPickUp(stack)) {
            MobInventory inv = carrier.getInventory();
            if (!inv.canAddItem(stack)) return;
            if (!mob.level().gameEvents().mobPickup(mob, itemEntity, inv.copy().addItem(stack).count(), false)) return;
            stack = itemEntity.getItem();   // 처리기가 바꿨을 수 있다
            mob.onItemPickup(itemEntity);
            int n = stack.count();
            ItemStack remaining = inv.addItem(stack);
            itemEntity.broadcastTake(mob, n - remaining.count());
            if (remaining.isEmpty()) itemEntity.discard(org.domi.furnace.api.event.entity.EntityRemoveEvent.Cause.PICKUP);
            else itemEntity.setItem(remaining);
        }
    }

    default void readInventoryFromSave(NbtCompound tag) {
        if (tag.tags().get(INVENTORY_TAG) instanceof org.domi.furnace.server.net.io.nbt.NbtList l) getInventory().fromTag(l);
    }

    default void writeInventoryToSave(NbtCompound tag) { tag.putList(INVENTORY_TAG, getInventory().createTag()); }
}
