// 겉날개로 날면서 폭죽을 써 가속할 때(Paper PlayerElytraBoostEvent): 폭죽 엔티티를 만든 직후(월드에 넣기 전) 소유 region 스레드에서 불린다.
// firework 는 아직 월드에 없는 엔티티의 핸들(스폰 이벤트와 같다). 취소하면 폭죽을 넣지 않는다. consumeItem 을 끄면 아이템이 줄지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerElytraBoostEvent extends PlayerEvent implements Cancellable {

    private final ItemStack item;
    private final Entity firework;
    private final Hand hand;
    private boolean consumeItem = true;
    private boolean cancelled;

    public PlayerElytraBoostEvent(Player player, ItemStack item, Entity firework, Hand hand) {
        super(player);
        this.item = item;
        this.firework = firework;
        this.hand = hand;
    }

    public ItemStack item() { return item; }

    public Entity firework() { return firework; }

    public Hand hand() { return hand; }

    public boolean consumeItem() { return consumeItem; }

    public void consumeItem(boolean consumeItem) { this.consumeItem = consumeItem; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
