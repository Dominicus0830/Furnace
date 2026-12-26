// 플레이어가 가운데 버튼으로 인벤토리의 아이템을 손에 드는 순간 플레이어의 region 스레드에서 불린다(Paper PlayerPickItemEvent). 취소하면 아무것도 옮기지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerPickItemEvent extends PlayerEvent implements Cancellable {

    private int targetSlot;
    private int sourceSlot;
    private boolean cancelled;

    public PlayerPickItemEvent(Player player, int targetSlot, int sourceSlot) {
        super(player);
        this.targetSlot = targetSlot;
        this.sourceSlot = sourceSlot;
    }

    /** 아이템이 올 단축 칸(0~8). */
    public int targetSlot() { return targetSlot; }

    public void targetSlot(int targetSlot) { this.targetSlot = targetSlot; }

    /** 아이템이 있는 인벤토리 칸(0~35). 인벤토리에 없으면 -1 이고, 그때 크리에이티브면 새로 만들어 손에 든다. */
    public int sourceSlot() { return sourceSlot; }

    public void sourceSlot(int sourceSlot) { this.sourceSlot = sourceSlot; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
