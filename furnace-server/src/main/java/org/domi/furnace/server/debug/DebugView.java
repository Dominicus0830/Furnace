// 구독자 한 사람이 지금까지 받은 범위(바닐라 TrackingDebugSynchronizer.subscribedPlayers + 청크·엔티티 추적 시작 알림).
// 새 청크·새 엔티티·새로 켠 종류에는 지금 값을 한 번 먼저 보낸다. 그 플레이어의 region 스레드만 만진다.
package org.domi.furnace.server.debug;

import java.util.HashSet;
import java.util.Set;

public final class DebugView {
    /** 다른 차원으로 옮기면 처음부터 다시(바닐라는 레벨마다 구독자 목록이 따로다). */
    public Object level;
    public int mask;
    public final Set<Object> chunks = new HashSet<>();
    public final Set<Integer> entities = new HashSet<>();
}
