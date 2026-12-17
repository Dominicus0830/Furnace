// 몹 길찾기가 만든 길(바닐라 Path) 하나 — 서버 객체를 그대로 보여 준다(몹이 따라가면 다음 칸 번호가 바뀐다).
// 몹을 든 region 스레드에서만 읽는다(아니면 ThreadOwnershipException). MobState.findPath·currentPath 가 준다.
package org.domi.furnace.api.entity;

import java.util.List;
import org.domi.furnace.api.world.BlockPos;

public interface MobPath {

    /** 길의 칸들(처음부터 끝까지, 사본). */
    List<BlockPos> nodes();

    /** 다음에 갈 칸 번호(바닐라 getNextNodeIndex). */
    int nextIndex();

    /** 마지막 칸(칸이 없으면 null). */
    BlockPos endNode();

    /** 목표까지 닿는 길인지(바닐라 canReach). */
    boolean canReach();
}
