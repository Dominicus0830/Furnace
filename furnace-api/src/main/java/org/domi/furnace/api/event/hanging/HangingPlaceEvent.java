// 그림·액자(발광 액자 포함)를 아이템으로 걸 때, 붙을 수 있는지 확인한 뒤 월드에 넣기 전에 그 칸을 가진 region 스레드에서 불린다(Paper HangingPlaceEvent).
// entity() 는 아직 월드에 없는 걸이 엔티티다. 취소하면 놓지 않고 아이템도 줄지 않는다.
// 플레이어가 끌던 동물을 울타리에 묶어 매듭이 생길 때도 불린다. 이때 면은 self 이고 아이템은 비었으며, 매듭은 Paper 처럼 이미 월드에 있다(취소하면 없앤다).
package org.domi.furnace.api.event.hanging;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.entity.EntityEvent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class HangingPlaceEvent extends EntityEvent implements Cancellable {

    private final Player player;
    private final String world;
    private final BlockPos block;
    private final String face;
    private final Hand hand;
    private final ItemStack item;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    /** @param player 놓은 플레이어(없으면 null)  @param block 클릭한 블록  @param face 클릭한 면(down·up·north·south·west·east, 울타리 매듭이면 self) */
    public HangingPlaceEvent(Entity hanging, Player player, String world, BlockPos block, String face, Hand hand, ItemStack item) {
        super(hanging);
        this.player = player;
        this.world = world;
        this.block = block;
        this.face = face;
        this.hand = hand;
        this.item = item;
    }

    public Entity hanging() { return entity(); }

    /** 놓은 플레이어. 플레이어가 아니면 null. */
    public Player player() { return player; }

    public String world() { return world; }

    /** 클릭한 블록(걸이는 그 면 앞 칸에 붙는다). */
    public BlockPos block() { return block; }

    public String blockFace() { return face; }

    public Hand hand() { return hand; }

    public ItemStack item() { return item; }
}
