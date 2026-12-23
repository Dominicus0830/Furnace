// 플레이어가 물 양동이로 물고기, 올챙이, 아홀로틀을 담기 직전에 그 엔티티를 가진 region 스레드에서 불린다. 받을 양동이를 바꿀 수 있고, 취소하면 담지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;

public final class PlayerBucketEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity entity;
    private final ItemStack originalBucket;
    private ItemStack entityBucket;
    private final Hand hand;
    private boolean cancelled;

    public PlayerBucketEntityEvent(Player player, Entity entity, ItemStack originalBucket, ItemStack entityBucket, Hand hand) {
        super(player);
        this.entity = entity;
        this.originalBucket = originalBucket;
        this.entityBucket = entityBucket;
        this.hand = hand;
    }

    /** 담기는 엔티티. */
    public Entity entity() { return entity; }

    /** 들고 있던 물 양동이. */
    public ItemStack originalBucket() { return originalBucket; }

    /** 받을 양동이. */
    public ItemStack entityBucket() { return entityBucket; }

    public void entityBucket(ItemStack entityBucket) { this.entityBucket = entityBucket; }

    /** 쓴 손. */
    public Hand hand() { return hand; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
