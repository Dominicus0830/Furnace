// 플레이어가 블록 부수기를 도중에 그만뒀을 때 그 칸 region 스레드에서 불린다(Bukkit BlockDamageAbortEvent). 취소할 수 없다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockDamageAbortEvent extends BlockEvent {

    private final Player player;
    private final ItemStack item;

    public BlockDamageAbortEvent(String world, BlockPos pos, Player player, ItemStack item) {
        super(world, pos);
        this.player = player;
        this.item = item;
    }

    public Player player() { return player; }

    public ItemStack item() { return item; }
}
