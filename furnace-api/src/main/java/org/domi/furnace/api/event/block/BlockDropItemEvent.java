// 플레이어가 블록을 부수고 떨어질 아이템이 정해진 뒤(월드에 들어가기 전) 그 블록의 region 스레드에서 불린다.
// 취소하면 아무것도 떨구지 않는다. items 에서 빼면 그 아이템은 안 떨어진다. BlockBreakEvent#setDropItems(false) 면 부르지 않는다.
package org.domi.furnace.api.event.block;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class BlockDropItemEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private final BlockData oldData;
    private final List<Entity> items;
    private boolean cancelled;

    /** items: 아직 월드에 들어가지 않은 아이템 엔티티(고칠 수 있는 목록). */
    public BlockDropItemEvent(String world, BlockPos pos, BlockData oldData, Player player, List<Entity> items) {
        super(world, pos);
        this.oldData = oldData;
        this.player = player;
        this.items = items;
    }

    public Player player() { return player; }

    /** 부수기 전의 블록. */
    public BlockData oldData() { return oldData; }

    /** 떨어질 아이템 엔티티 목록 — 빼면 떨어지지 않는다. */
    public List<Entity> items() { return items; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
