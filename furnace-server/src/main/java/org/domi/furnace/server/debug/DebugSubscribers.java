// 바닐라 ServerDebugSubscribers: 클라이언트는 원하는 구독 집합을 통째로 보내고(빼고 다시 보내면 끊긴다), 요청은 누구 것이나 남지만
// 값은 그 순간 OP 인 플레이어만 받는다. 켜진 종류(enabled)는 전역 박동이 한 번 계산하고, region 스레드의 걸개는 그 volatile 하나만 읽는다 —
// 구독자가 없으면 틱이 하는 일은 그 읽기뿐이다. 틱 시간 표본은 틱 하나당 한 번 [FULL_TICK, TICK_SERVER_METHOD, SCHEDULED_TASKS, IDLE] 4칸(ns)이며
// Furnace 는 전역 박동(scheduledTick)의 소요를 그 틱 시간으로 쓴다.
package org.domi.furnace.server.debug;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.net.protocol.play.DebugSample;

@VanillaPort("net.minecraft.util.debug.ServerDebugSubscribers")
public final class DebugSubscribers {

    private final Map<Player, Integer> requested = new ConcurrentHashMap<>();
    private final Predicate<Player> isOp;
    private volatile int enabled;
    /** 켜진 종류가 하나도 없게 될 때마다 하나 오른다 — 그 전에 보낸 값의 기억(DebugCache)을 버린다(바닐라 clear()). */
    private volatile int epoch;

    public DebugSubscribers(Predicate<Player> isOp) { this.isOp = isOp; }

    /** ServerPlayer.requestDebugSubscriptions: 앞 요청을 바꾼다. mask 는 {@link DebugKind#bit()} 의 합. */
    public void request(Player p, int mask) {
        if (mask != 0) requested.put(p, mask);
        else requested.remove(p);
    }

    public boolean hasSubscribers() { return !requested.isEmpty(); }

    public int size() { return requested.size(); }

    /** 지금 OP 인 누군가가 구독 중인 종류들(마지막 전역 박동 기준). */
    public int enabled() { return enabled; }

    public boolean wants(DebugKind kind) { return (enabled & kind.bit()) != 0; }

    public int epoch() { return epoch; }

    /** ServerPlayer.debugSubscriptions: 권한이 없으면 빈 집합. */
    public int maskFor(Player p) {
        Integer m = requested.get(p);
        return m == null || p.isDisconnected() || !isOp.test(p) ? 0 : m;
    }

    /** 전역 박동 하나가 끝났을 때(전역 스레드): 나간 구독자는 빼고 켜진 종류를 다시 센 뒤, 구독한 OP 에게 표본을 보낸다. */
    public void tick(long fullNanos, long tookNanos) {
        int all = 0;
        DebugSample packet = null;
        for (Iterator<Map.Entry<Player, Integer>> it = requested.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Player, Integer> e = it.next();
            Player p = e.getKey();
            if (p.isDisconnected()) { it.remove(); continue; }
            if (!isOp.test(p)) continue;
            int mask = e.getValue();
            all |= mask;
            if ((mask & DebugKind.DEDICATED_SERVER_TICK_TIME.bit()) == 0) continue;
            if (packet == null) {
                packet = new DebugSample(new long[] {fullNanos, tookNanos, 0L, Math.max(0L, fullNanos - tookNanos)}, DebugSample.TICK_TIME);
            }
            p.send(packet);
        }
        if (all == 0 && enabled != 0) epoch++;
        enabled = all;
    }
}
