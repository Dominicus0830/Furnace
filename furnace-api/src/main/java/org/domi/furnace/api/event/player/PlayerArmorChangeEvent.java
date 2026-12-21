// 플레이어의 방어구 칸(머리·가슴·다리·발) 아이템이 바뀐 걸 region 틱이 알아챌 때 그 플레이어의 region 스레드에서 불린다(Paper PlayerArmorChangeEvent).
// 접속 직후 첫 동기에도(옛 아이템이 빈 칸) Paper 처럼 입고 있는 방어구마다 불린다. 취소할 수 없다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerArmorChangeEvent extends PlayerEvent {

    /** 방어구 칸. */
    public enum Slot { HEAD, CHEST, LEGS, FEET }

    private final Slot slot;
    private final ItemStack oldItem;
    private final ItemStack newItem;

    public PlayerArmorChangeEvent(Player player, Slot slot, ItemStack oldItem, ItemStack newItem) {
        super(player);
        this.slot = slot;
        this.oldItem = oldItem;
        this.newItem = newItem;
    }

    public Slot slot() { return slot; }

    public ItemStack oldItem() { return oldItem; }

    public ItemStack newItem() { return newItem; }
}
