// 끝 드래곤이 죽어 받침대 위에 알을 놓기 직전 그 칸 region 스레드에서 불린다(Paper DragonEggFormEvent, BlockFormEvent 의 하위).
// 이미 드래곤을 잡은 적이 있으면 Paper 처럼 취소된 채로 와서(처리기가 풀면 놓는다) 취소가 그대로면 놓지 않는다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class DragonEggFormEvent extends BlockFormEvent {

    public DragonEggFormEvent(String world, BlockPos pos, BlockData oldData, BlockData newData) { super(world, pos, oldData, newData); }
}
