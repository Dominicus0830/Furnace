// 스펀지가 물을 빨아들일 칸이 정해진 뒤, 적용 전에 스펀지의 region 스레드에서 불린다(Paper SpongeAbsorbEvent).
// 취소하면 아무것도 안 바뀌고 스펀지도 젖지 않는다.
package org.domi.furnace.api.event.block;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.BlockSnapshot;

public final class SpongeAbsorbEvent extends BlockEvent implements Cancellable {

    private List<BlockSnapshot> blocks;
    private boolean cancelled;

    public SpongeAbsorbEvent(String world, BlockPos pos, List<BlockSnapshot> blocks) {
        super(world, pos);
        this.blocks = new ArrayList<>(blocks);
    }

    /** 바뀔 블록들(빨아들인 뒤의 모습, 복사본). */
    public List<BlockSnapshot> blocks() { return List.copyOf(blocks); }

    public void setBlocks(List<BlockSnapshot> blocks) { this.blocks = new ArrayList<>(blocks); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
