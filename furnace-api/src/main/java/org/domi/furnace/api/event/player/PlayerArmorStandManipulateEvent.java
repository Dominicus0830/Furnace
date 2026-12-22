// 플레이어가 갑옷 거치대의 장비를 넣거나 빼거나 바꾸기 직전에 거치대를 가진 region 스레드에서 불린다(Paper PlayerArmorStandManipulateEvent). 취소하면 그대로다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.EquipmentSlot;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerArmorStandManipulateEvent extends PlayerEvent implements Cancellable {

    private final Entity stand;
    private final ItemStack playerItem;
    private final ItemStack standItem;
    private final EquipmentSlot slot;
    private final boolean mainHand;
    private boolean cancelled;

    public PlayerArmorStandManipulateEvent(Player player, Entity stand, ItemStack playerItem, ItemStack standItem, EquipmentSlot slot, boolean mainHand) {
        super(player);
        this.stand = stand;
        this.playerItem = playerItem;
        this.standItem = standItem;
        this.slot = slot;
        this.mainHand = mainHand;
    }

    /** 갑옷 거치대. */
    public Entity stand() { return stand; }

    /** 플레이어가 든 아이템(빈 손이면 EMPTY). */
    public ItemStack playerItem() { return playerItem; }

    /** 거치대의 그 칸에 있는 아이템(없으면 EMPTY). */
    public ItemStack standItem() { return standItem; }

    /** 바꿀 거치대 칸. */
    public EquipmentSlot slot() { return slot; }

    /** 플레이어가 쓴 손이 주 손이면 참. */
    public boolean isMainHand() { return mainHand; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
