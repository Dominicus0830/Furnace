// 플레이어 인벤토리 칸의 내용이 바뀐 것을 서버가 알아챈 순간 플레이어의 region 스레드에서 불린다(Paper PlayerInventorySlotChangeEvent). 알림이고 되돌릴 수 없다.
// 제작 결과 칸과 상자 같은 다른 보관함의 칸은 알리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerInventorySlotChangeEvent extends PlayerEvent {

    private final int rawSlot;
    private final int slot;
    private final ItemStack oldItem;
    private final ItemStack newItem;
    private boolean triggerAdvancements;

    public PlayerInventorySlotChangeEvent(Player player, int rawSlot, int slot, ItemStack oldItem, ItemStack newItem, boolean triggerAdvancements) {
        super(player);
        this.rawSlot = rawSlot;
        this.slot = slot;
        this.oldItem = oldItem;
        this.newItem = newItem;
        this.triggerAdvancements = triggerAdvancements;
    }

    /** 지금 창에서 센 칸 번호. */
    public int rawSlot() { return rawSlot; }

    /** 인벤토리 칸 번호(0~8 단축 칸, 9~35, 36~39 방어구, 40 보조 손). */
    public int slot() { return slot; }

    /** 바뀌기 전 아이템(없었으면 EMPTY). */
    public ItemStack oldItem() { return oldItem; }

    /** 바뀐 뒤 아이템(없으면 EMPTY). */
    public ItemStack newItem() { return newItem; }

    /** 인벤토리가 바뀐 것을 발전 과제가 알게 할 것인가. 기본은 참. */
    public boolean triggerAdvancements() { return triggerAdvancements; }

    public void triggerAdvancements(boolean triggerAdvancements) { this.triggerAdvancements = triggerAdvancements; }
}
