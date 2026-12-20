// 유체(물)가 흘러들거나 피스톤이 밀어 블록이 부서질 때, 드롭이 정해진 뒤 월드에 놓기 전에 그 칸 region 스레드에서 불린다
// (Paper BlockBreakBlockEvent). 취소는 없다. 드롭 목록과 경험치를 처리기가 바꿀 수 있고, 바뀐 값대로 떨어진다.
// block 은 부서지는 칸, source 는 부순 쪽(물이 흘러나온 칸·피스톤 칸).
package org.domi.furnace.api.event.block;

import java.util.List;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BlockBreakBlockEvent extends BlockEvent {

    private final BlockPos source;
    private final List<ItemStack> drops;
    private int expToDrop;

    public BlockBreakBlockEvent(String world, BlockPos pos, BlockPos source, List<ItemStack> drops, int expToDrop) {
        super(world, pos);
        this.source = source;
        this.drops = drops;
        this.expToDrop = expToDrop;
    }

    public BlockPos source() { return source; }

    /** 바꿀 수 있는 드롭 목록. */
    public List<ItemStack> drops() { return drops; }

    public int expToDrop() { return expToDrop; }

    public void setExpToDrop(int expToDrop) { this.expToDrop = expToDrop; }
}
