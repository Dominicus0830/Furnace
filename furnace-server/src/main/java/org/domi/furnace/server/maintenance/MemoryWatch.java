// GC 가 끝날 때마다 남은 힙을 본다. 많이 찼으면 틱하지 않는 청크를 압축해 두게 하고(Region.freezeColdChunks), 거의 찼으면 다시 만들 수 있는
// 것(보낸 청크의 패킷 본문)을 놓게 한다. 다 차서 할당이 실패한 뒤에는
// 틱·네트워크·저장이 함께 무너져 늦다.
package org.domi.furnace.server.maintenance;

import com.sun.management.GarbageCollectionNotificationInfo;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.util.HashSet;
import java.util.Set;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;

public final class MemoryWatch {

    /** GC 뒤에도 이만큼 차 있으면 놓는다. */
    static final double TIGHT = 0.85;
    /** 다시 놓기까지의 틈. */
    static final long INTERVAL_NANOS = 1_000_000_000L;

    /** GC 뒤에 이만큼 차 있으면 틱하지 않는 청크를 압축하기 시작하고, {@link #ROOMY} 아래로 내려갈 때까지 이어 한다. */
    static final double FILLING = 0.65, ROOMY = 0.50;

    private static volatile boolean tight, filling;

    private final Runnable release;
    private final Set<String> heapPools = new HashSet<>();
    private long last = System.nanoTime() - INTERVAL_NANOS;

    private MemoryWatch(Runnable release) { this.release = release; }

    /** 마지막 GC 뒤에도 힙이 거의 찼는가 — 그동안은 미리 만들어 두는 것을 줄인다. */
    public static boolean tight() { return tight; }

    /** 힙이 많이 찼는가 — 그동안은 틱하지 않는 청크의 배열을 압축해 둔다. */
    public static boolean filling() { return filling; }

    /** 시험용: 힙과 상관없이 압축을 켜고 끈다. */
    public static void filling(boolean on) { filling = on; }

    /** 앞 상태와 지금 찬 정도로 정하는 {@link #filling}. */
    static boolean filling(boolean was, double used) { return used >= (was ? ROOMY : FILLING); }

    /** release 는 GC 알림 스레드에서 불린다. */
    public static void start(Runnable release) {
        var w = new MemoryWatch(release);
        for (MemoryPoolMXBean p : ManagementFactory.getMemoryPoolMXBeans()) if (p.getType() == MemoryType.HEAP) w.heapPools.add(p.getName());
        for (var gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            if (!(gc instanceof NotificationEmitter e)) continue;
            e.addNotificationListener((n, back) -> {
                if (n.getType().equals(GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION)) {
                    w.afterGc(GarbageCollectionNotificationInfo.from((CompositeData) n.getUserData()));
                }
            }, null, null);
        }
    }

    private synchronized void afterGc(GarbageCollectionNotificationInfo info) {
        long used = 0;
        for (var e : info.getGcInfo().getMemoryUsageAfterGc().entrySet()) if (heapPools.contains(e.getKey())) used += e.getValue().getUsed();
        double full = (double) used / Runtime.getRuntime().maxMemory();
        tight = full >= TIGHT;
        filling = filling(filling, full);
        long now = System.nanoTime();
        if (!tight || now - last < INTERVAL_NANOS) return;
        last = now;
        release.run();
    }
}
