// 금고·시련 생성기가 보상을 내기 직전에 불린다(Paper BlockDispenseLootEvent). 취소하면 내지 않는다(넣은 열쇠는 이미 쓰였다).
package org.domi.furnace.api.event.block;

import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockDispenseLootEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private List<ItemStack> loot;
    private boolean cancelled;

    public BlockDispenseLootEvent(String world, BlockPos pos, Player player, List<ItemStack> loot) {
        super(world, pos);
        this.player = player;
        this.loot = List.copyOf(loot);
    }

    /** 열쇠를 넣은 플레이어(시련 생성기면 null). */
    public Player player() { return player; }

    public List<ItemStack> loot() { return loot; }

    public void setLoot(List<ItemStack> loot) { this.loot = List.copyOf(loot); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
