// 블록을 놓을 수 있는지 서버가 판정한 직후, 놓는 칸의 region 스레드에서 불린다(Paper BlockCanBuildEvent).
// setBuildable 로 결과를 뒤집을 수 있다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class BlockCanBuildEvent extends BlockEvent {

    private final Player player;
    private final BlockData data;
    private final boolean offHand;
    private boolean buildable;

    public BlockCanBuildEvent(String world, BlockPos pos, Player player, BlockData data, boolean buildable, boolean offHand) {
        super(world, pos);
        this.player = player;
        this.data = data;
        this.buildable = buildable;
        this.offHand = offHand;
    }

    /** 놓는 플레이어(발사기 등이면 null). */
    public Player player() { return player; }

    /** 놓으려는 블록. */
    public BlockData data() { return data; }

    /** 왼손으로 놓는가. */
    public boolean offHand() { return offHand; }

    public boolean isBuildable() { return buildable; }

    public void setBuildable(boolean buildable) { this.buildable = buildable; }
}
