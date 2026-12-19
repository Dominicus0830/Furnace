// 뼛가루(플레이어·발사기)가 블록을 자라게 해 바뀔 블록이 정해진 뒤, 적용 전에 클릭한 칸의 region 스레드에서 불린다(Paper BlockFertilizeEvent).
// 취소하면 아무것도 안 바뀐다(뼛가루는 이미 줄어 있다). 나무가 자랐고 StructureGrowEvent 가 취소됐으면 취소된 채로 불린다.
package org.domi.furnace.api.event.block;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.BlockSnapshot;

public final class BlockFertilizeEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private List<BlockSnapshot> blocks;
    private boolean cancelled;

    public BlockFertilizeEvent(String world, BlockPos pos, Player player, List<BlockSnapshot> blocks, boolean cancelled) {
        super(world, pos);
        this.player = player;
        this.blocks = new ArrayList<>(blocks);
        this.cancelled = cancelled;
    }

    /** 뼛가루를 쓴 플레이어(발사기면 null). */
    public Player player() { return player; }

    /** 바뀔 블록들(복사본). */
    public List<BlockSnapshot> blocks() { return List.copyOf(blocks); }

    public void setBlocks(List<BlockSnapshot> blocks) { this.blocks = new ArrayList<>(blocks); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
