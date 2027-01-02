// F3 디버그 표본 구독(dedicated_server_tick_time) — 바닐라 ServerDebugSubscribers 와 같은 결과: 클라이언트는 원하는 구독 집합을 통째로 보내고
// (빼고 다시 보내면 끊긴다), 요청은 누구 것이나 남지만 표본은 그 순간 OP 인 플레이어만 받는다. 표본은 틱 하나당 한 번
// [FULL_TICK, TICK_SERVER_METHOD, SCHEDULED_TASKS, IDLE] 4칸(ns)이다. Furnace 는 전역 박동(scheduledTick)의 소요를 그 틱 시간으로 쓴다.
package org.domi.furnace.server.net;

import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.DebugSample;

@VanillaPort("net.minecraft.util.debug.ServerDebugSubscribers")
public final class DebugSampleSubscribers {

    private static final long TICK_NANOS = 50_000_000L;

    private final Set<Player> subscribers = ConcurrentHashMap.newKeySet();
    private final Predicate<Player> isOp;

    public DebugSampleSubscribers(Predicate<Player> isOp) { this.isOp = isOp; }

    /** debug_subscription 레지스트리의 dedicated_server_tick_time 번호. */
    static final int TICK_TIME_SUBSCRIPTION = org.domi.furnace.server.item.ItemContext.id("minecraft:debug_subscription", "minecraft:dedicated_server_tick_time");

    /** ServerPlayer.requestDebugSubscriptions: 앞 요청을 바꾼다. */
    public void request(Player p, boolean tickTime) {
        if (tickTime) subscribers.add(p);
        else subscribers.remove(p);
    }

    public boolean hasSubscribers() { return !subscribers.isEmpty(); }

    public int size() { return subscribers.size(); }

    /** 전역 박동 하나가 끝났을 때(전역 스레드): 나간 구독자는 빼고, 지금 OP 인 구독자에게 표본을 보낸다. */
    public void tick(long fullNanos, long tookNanos) {
        if (subscribers.isEmpty()) return;
        DebugSample packet = null;
        for (Iterator<Player> it = subscribers.iterator(); it.hasNext(); ) {
            Player p = it.next();
            if (p.isDisconnected()) { it.remove(); continue; }
            if (!isOp.test(p)) continue;
            if (packet == null) {
                packet = new DebugSample(new long[] {fullNanos, tookNanos, 0L, Math.max(0L, fullNanos - tookNanos)}, DebugSample.TICK_TIME);
            }
            p.send(packet);
        }
    }
}
