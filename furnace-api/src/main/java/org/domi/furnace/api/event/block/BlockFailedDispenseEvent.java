// 발사기·공급기가 비어 있어 내보내지 못할 때 실패 소리를 내기 직전 그 칸 region 스레드에서 불린다(Paper BlockFailedDispenseEvent).
// playEffect 를 끄면 소리(와 발사기의 block_activate 게임 이벤트)가 없다. 취소는 없다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.world.BlockPos;

public final class BlockFailedDispenseEvent extends BlockEvent {

    private boolean playEffect = true;

    public BlockFailedDispenseEvent(String world, BlockPos pos) { super(world, pos); }

    public boolean playEffect() { return playEffect; }

    public void setPlayEffect(boolean playEffect) { this.playEffect = playEffect; }
}
