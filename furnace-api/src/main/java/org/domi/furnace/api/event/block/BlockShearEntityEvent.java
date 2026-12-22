// 발사기의 가위가 동물을 깎기 직전에 불린다(Paper BlockShearEntityEvent). 취소하면 그 동물은 건너뛴다.
package org.domi.furnace.api.event.block;

import java.util.List;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockShearEntityEvent extends BlockEvent implements Cancellable {

    private final Entity entity;
    private final ItemStack tool;
    private List<ItemStack> drops;
    private boolean cancelled;

    /** pos 는 발사기 칸이다. */
    public BlockShearEntityEvent(String world, BlockPos pos, Entity entity, ItemStack tool, List<ItemStack> drops) {
        super(world, pos);
        this.entity = entity;
        this.tool = tool;
        this.drops = List.copyOf(drops);
    }

    public Entity entity() { return entity; }

    public ItemStack tool() { return tool; }

    public List<ItemStack> drops() { return drops; }

    public void setDrops(List<ItemStack> drops) { this.drops = List.copyOf(drops); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
