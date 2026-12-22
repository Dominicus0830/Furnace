// 플레이어가 가위로 호박을 깎거나 벌집에서 벌집 조각을 따기 직전에, 블록의 region 스레드에서 불린다(Paper PlayerShearBlockEvent).
// 취소하면 아무 일도 없다. 떨어질 아이템은 바꿀 수 있다.
package org.domi.furnace.api.event.block;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerShearBlockEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private final ItemStack item;
    private final boolean offHand;
    private List<ItemStack> drops;
    private boolean cancelled;

    public PlayerShearBlockEvent(String world, BlockPos pos, Player player, ItemStack item, boolean offHand, List<ItemStack> drops) {
        super(world, pos);
        this.player = player;
        this.item = item;
        this.offHand = offHand;
        this.drops = new ArrayList<>(drops);
    }

    public Player player() { return player; }

    /** 쓴 가위. */
    public ItemStack item() { return item; }

    public boolean offHand() { return offHand; }

    /** 떨어질 아이템(복사본). */
    public List<ItemStack> drops() { return List.copyOf(drops); }

    public void setDrops(List<ItemStack> drops) { this.drops = new ArrayList<>(drops); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
