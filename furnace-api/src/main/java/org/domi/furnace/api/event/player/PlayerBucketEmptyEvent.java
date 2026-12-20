// 플레이어가 찬 양동이(물·용암·가루눈·몹 양동이)를 붓기 직전, 놓을 수 있는 칸을 정한 뒤 월드를 바꾸기 전에 불린다(Paper PlayerBucketEmptyEvent). 취소하면 붓지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerBucketEmptyEvent extends PlayerEvent implements Cancellable {

    private final String world;
    private final BlockPos block;
    private final BlockPos clicked;
    private final String face;
    private final Hand hand;
    private final ItemStack bucket;
    private ItemStack item;
    private boolean cancelled;

    /** @param block 붓는 칸  @param clicked 시선이 맞은 블록  @param face 맞은 면(down·up·north·south·west·east)  @param bucket 쓴 양동이  @param item 붓고 나서 손에 남을 아이템(기본은 빈 양동이 하나, 비우면 아무것도 안 남긴다) */
    public PlayerBucketEmptyEvent(Player player, String world, BlockPos block, BlockPos clicked, String face, Hand hand, ItemStack bucket, ItemStack item) {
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

    /** 붓고 나서 손에 남을 아이템(기본은 빈 양동이 하나, 비우면 아무것도 안 남긴다) */
    public ItemStack item() { return item; }

    public void setItem(ItemStack item) { this.item = item; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
