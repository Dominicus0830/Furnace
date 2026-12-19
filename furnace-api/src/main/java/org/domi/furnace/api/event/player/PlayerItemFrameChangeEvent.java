// 플레이어가 액자에 아이템을 넣거나(PLACE) 빼거나(REMOVE) 돌릴 때(ROTATE) 그 액자를 가진 region 스레드에서 불린다. 취소하면 아무 일도 없다(Paper PlayerItemFrameChangeEvent).
// 아이템을 바꾸면 바뀐 아이템이 액자에 들어가거나(PLACE·ROTATE) 떨어진다(REMOVE).
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerItemFrameChangeEvent extends PlayerEvent implements Cancellable {

    public enum Action { PLACE, REMOVE, ROTATE }

    private final Entity frame;
    private final Action action;
    private ItemStack item;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public PlayerItemFrameChangeEvent(Player player, Entity frame, ItemStack item, Action action) {
        super(player);
        this.frame = frame;
        this.item = item;
        this.action = action;
    }

    public Entity frame() { return frame; }

    public Action action() { return action; }

    /** 들어가거나 빠지거나 돌아가는 아이템(액자 속 아이템 또는 손에 든 아이템). */
    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = item; }
}
