// 플레이어가 가위로 개체(양·버섯소·눈사람·보그드)를 깎을 때, 깎기 가능 확인 뒤 소리·깎임 처리 전에 플레이어의 region 스레드에서 불린다(Paper PlayerShearEntityEvent).
// 취소하면 깎지 않고 가위도 닳지 않는다. 깎기 전리품 목록 바꾸기는 아직 지원하지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerShearEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity entity;
    private final ItemStack item;
    private final Hand hand;
    private boolean cancelled;

    public PlayerShearEntityEvent(Player player, Entity entity, ItemStack item, Hand hand) {
        super(player);
        this.entity = entity;
        this.item = item;
        this.hand = hand;
    }

    public Entity entity() { return entity; }

    public ItemStack item() { return item; }

    public Hand hand() { return hand; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
