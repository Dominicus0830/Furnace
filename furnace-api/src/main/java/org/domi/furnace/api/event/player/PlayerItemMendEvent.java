// 수선(mending)으로 장비가 고쳐지기 직전에 플레이어의 region 스레드에서 불린다(경험치 구슬 줍기·Player.applyMending).
// repairAmount 는 고칠 내구도(바꿀 수 있다), consumedExperience 는 그만큼 고치느라 쓰는 경험치다. 취소하면 아무것도 고치지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.EquipmentSlot;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerItemMendEvent extends PlayerEvent implements Cancellable {

    private final Entity orb;
    private final EquipmentSlot slot;
    private final ItemStack item;
    private final int consumedExperience;
    private int repairAmount;
    private boolean cancelled;

    public PlayerItemMendEvent(Player player, Entity orb, EquipmentSlot slot, ItemStack item, int repairAmount, int consumedExperience) {
        super(player);
        this.orb = orb;
        this.slot = slot;
        this.item = item;
        this.repairAmount = repairAmount;
        this.consumedExperience = consumedExperience;
    }

    /** 이 수선을 일으킨 경험치 구슬(applyMending 은 월드에 없는 임시 구슬). */
    public Entity orb() { return orb; }

    public EquipmentSlot slot() { return slot; }

    /** 고쳐질 아이템(고치기 전 복사본). */
    public ItemStack item() { return item; }

    public int repairAmount() { return repairAmount; }

    public void setRepairAmount(int repairAmount) { this.repairAmount = repairAmount; }

    public int consumedExperience() { return consumedExperience; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
