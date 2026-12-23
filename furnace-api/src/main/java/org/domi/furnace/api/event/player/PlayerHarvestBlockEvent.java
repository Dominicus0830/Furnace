// 플레이어가 달콤한 열매 덤불이나 동굴 덩굴의 열매를 손으로 따기 직전에 그 칸의 region 스레드에서 불린다. 떨어질 물건 목록을 바꿀 수 있고, 취소하면 따지 않는다.
package org.domi.furnace.api.event.player;

import java.util.List;
import org.domi.furnace.api.entity.Hand;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockSnapshot;

public final class PlayerHarvestBlockEvent extends PlayerEvent implements Cancellable {

    private final BlockSnapshot block;
    private final Hand hand;
    private final List<ItemStack> items;
    private boolean cancelled;

    public PlayerHarvestBlockEvent(Player player, BlockSnapshot block, Hand hand, List<ItemStack> items) {
        super(player);
        this.block = block;
        this.hand = hand;
        this.items = items;
    }

    /** 열매가 달린 블록. */
    public BlockSnapshot block() { return block; }

    /** 쓴 손. */
    public Hand hand() { return hand; }

    /** 떨어질 물건. 바꿀 수 있는 목록이다. */
    public List<ItemStack> items() { return items; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
