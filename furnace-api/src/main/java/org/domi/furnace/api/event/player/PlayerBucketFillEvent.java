// 플레이어가 빈 양동이로 유체를 뜰 때, 뜰 수 있는지 확인한 뒤 월드를 바꾸기 전에 플레이어의 region 스레드에서 불린다(Paper PlayerBucketFillEvent). 취소하면 뜨지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerBucketFillEvent extends PlayerEvent implements Cancellable {

    private final String world;
    private final BlockPos block;
    private final BlockPos clicked;
    private final String face;
    private final Hand hand;
    private final ItemStack bucket;
    private ItemStack item;
    private boolean cancelled;

    /** @param block 뜨는 블록(클릭한 블록과 같다)  @param clicked 시선이 맞은 블록  @param face 맞은 면(down·up·north·south·west·east)  @param bucket 쓴 양동이  @param item 손에 들어올 채운 양동이(바꿀 수 있다) */
    public PlayerBucketFillEvent(Player player, String world, BlockPos block, BlockPos clicked, String face, Hand hand, ItemStack bucket, ItemStack item) {
        super(player);
        this.world = world;
        this.block = block;
        this.clicked = clicked;
        this.face = face;
        this.hand = hand;
        this.bucket = bucket;
        this.item = item;
    }

    public String world() { return world; }

    public BlockPos block() { return block; }

    public BlockPos clickedBlock() { return clicked; }

    public String blockFace() { return face; }

    public Hand hand() { return hand; }

    /** 쓴 양동이(손에 든 것). */
    public ItemStack bucket() { return bucket; }

    /** 손에 들어올 채운 양동이(바꿀 수 있다) */
    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = item; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
