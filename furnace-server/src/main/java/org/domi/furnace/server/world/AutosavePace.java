// 자동 저장의 속도 조절. 월드의 region 들은 같은 박자(5분)에 자동 저장을 시작한다. region 마다 틱 예산만 지키면 region 이 많을 때
// 청크 수천 개를 몇 초에 몰아 저장하고, 저장용 사본·NBT 가 한꺼번에 살아 있어 바로 그때의 메모리 청소가 가장 길어진다(60명이 흩어진 장면).
// 바닐라·Paper 도 청크 저장은 틱마다 조금씩 한다. 여기서는 월드 전체가 이 문 하나를 지나며 저장한다. 무엇을 저장하는지는 바뀌지 않는다.
package org.domi.furnace.server.world;

import java.util.concurrent.atomic.AtomicLong;

final class AutosavePace {

    /** 청크가 적어도 이만큼(초당)은 저장한다. */
    static final int MIN_PER_SECOND = 160;
    /** 올라온 청크가 모두 바뀌었어도 이 안에 끝나게 한다. 자동 저장 간격의 1/4 이 더 짧으면 그쪽. */
    private static final long SPREAD_NANOS = 60_000_000_000L;
    /** 쉬는 동안 쌓이는 몫(2틱 치). region 하나가 틱마다 한 번만 와도 제 속도를 다 쓴다. */
    static final long BURST_NANOS = 100_000_000L;
    /**
     * 레인에 밀린 저장이 모두 합쳐 이만큼이면 자동 저장은 기다린다. 저장본은 쓰일 때까지 살아 있다 — 줄이 길어 몇 초씩 기다리면 젊은 영역에서
     * 죽지 못하고 모두 오래된 영역으로 넘어가, 힙이 빠듯한 서버는 자동 저장마다 전체 GC(수 초 멈춤)가 난다. 짧은 줄로도 IO 스레드는 쉬지 않는다.
     */
    static final int QUEUE = 128;
    /** 줄이 줄지 않아도 이만큼에 하나는 저장한다 — 다른 저장이 끝없이 밀려도 자동 저장이 멈추지 않게. */
    static final long TRICKLE_NANOS = 50_000_000L;

    /** 다음 하나가 지나가도 되는 시각(System.nanoTime 자리). */
    private final AtomicLong next;

    AutosavePace(long now) { next = new AtomicLong(now); }

    /** 청크 하나를 지금 저장해도 되는가. 된다면 한 자리를 쓴다. 여러 region 스레드가 함께 부른다. */
    boolean take(long now, int loadedChunks, int autosaveTicks, int queuedWrites, boolean heapFilling) {
        boolean full = queuedWrites >= QUEUE;
        long step = stepNanos(loadedChunks, autosaveTicks, heapFilling);
        while (true) {
            long at = next.get();
            if (at - now > (full ? -TRICKLE_NANOS : 0)) return false;
            long from = full ? 0 : Math.max(at - now, -BURST_NANOS);
            if (next.compareAndSet(at, now + from + step)) return true;
        }
    }

    /**
     * 청크 하나당 간격(나노초). 힙이 많이 찼으면({@link org.domi.furnace.server.maintenance.MemoryWatch#filling}) 60초로 서두르지 않고 간격의 3/4 에
     * 펴 저장한다 — 저장본이 초당 수십 MB 씩 오래된 영역으로 넘어가 G1 의 표시 한 바퀴가 끝나기 전에 힙이 찬다. 기본 간격에 청크 13만 개면
     * 초당 약 600개다(Paper 는 많아야 480개).
     */
    static long stepNanos(int loadedChunks, int autosaveTicks, boolean heapFilling) {
        long interval = Math.max(1, autosaveTicks) * 50_000_000L;
        long spread = heapFilling ? interval / 4 * 3 : Math.min(SPREAD_NANOS, interval / 4);
        return Math.max(1, Math.min(1_000_000_000L / MIN_PER_SECOND, spread / Math.max(1, loadedChunks)));
    }
}
