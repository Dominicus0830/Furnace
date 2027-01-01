package org.domi.furnace.server.net;

import io.netty.channel.EventLoop;
import io.netty.util.concurrent.SingleThreadEventExecutor;

/**
 * region 차례 동안 네트워크 루프 깨우기를 모은다.
 *
 * <p>자는 이벤트 루프에 작업을 넣으면 넣은 스레드가 시스템 호출(eventfd 쓰기)로 깨운다. 한 틱에 수천 번 보내는 region 스레드가 그 값을 모두 치르고,
 * 루프가 많을수록 저마다 더 자주 자고 있어서 더 자주 깨운다(코어가 많은 서버에서 틱이 느려지던 까닭). 그래서 차례가 도는 동안에는 작업을 루프의 큐에
 * 넣기만 하고, 쌓인 지 {@link #HOLD_NANOS} 가 지났거나 차례가 끝나거나 스레드가 기다리기 직전에 루프마다 한 번만 깨운다.
 *
 * <p>큐는 루프의 원래 큐 하나 그대로라 순서는 바뀌지 않는다: 다른 스레드가 넣은 작업과도 넣은 순서대로 돌고, 루프가 이미 깨어 있으면 곧바로 돈다.
 * 늦어질 수 있는 것은 자고 있던 루프가 깨는 때뿐이다.
 */
public final class LoopWakes {
    /** 깨우기를 미루는 가장 긴 시간. 0 이면 모으지 않는다(앞뒤를 견줄 때). */
    static final long HOLD_NANOS = Long.getLong("furnace.net.wakeHoldMicros", 5_000L) * 1_000L;

    private static final Runnable WAKE = () -> {};
    private static final ThreadLocal<LoopWakes> LOCAL = ThreadLocal.withInitial(LoopWakes::new);

    /** 겹쳐 연 차례 수(틱 안에서 남의 region 작업을 거들 수 있다). 0 이면 모으지 않는다. */
    private int depth;
    /** 작업을 넣었지만 아직 깨우지 않은 루프. */
    private EventLoop[] asleep = new EventLoop[16];
    private int count;
    private long since;

    private LoopWakes() {}

    /** 이 스레드에서 모으기 시작한다. 꼭 {@link #end} 로 닫는다. */
    public static void begin() { LOCAL.get().depth++; }

    /** 모으기를 닫고 남은 루프를 깨운다. */
    public static void end() {
        LoopWakes w = LOCAL.get();
        w.depth--;
        w.wake();
    }

    /** 이 스레드가 곧 기다린다 — 미룬 것을 지금 깨운다. */
    public static void beforeWait() { LOCAL.get().wake(); }

    /** 보내는 일 없이 오래 도는 고리에서 부른다: 때가 지났으면 깨운다. */
    public static void poll() {
        LoopWakes w = LOCAL.get();
        if (w.count > 0 && System.nanoTime() - w.since >= HOLD_NANOS) w.wake();
    }

    /** {@code loop.execute(task)} 와 같다. 모으는 중이면 깨우기만 미룬다. */
    public static void execute(EventLoop loop, Runnable task) {
        LoopWakes w = LOCAL.get();
        if (w.depth == 0 || HOLD_NANOS <= 0 || !(loop instanceof SingleThreadEventExecutor one) || loop.inEventLoop()) {
            loop.execute(task);
            return;
        }
        one.lazyExecute(task);
        w.note(loop);
    }

    private void note(EventLoop loop) {
        long now = System.nanoTime();
        if (count == 0) since = now;
        for (int i = count - 1; i >= 0; i--) {
            if (asleep[i] == loop) {
                if (now - since >= HOLD_NANOS) wake();
                return;
            }
        }
        if (count == asleep.length) asleep = java.util.Arrays.copyOf(asleep, count * 2);
        asleep[count++] = loop;
        if (now - since >= HOLD_NANOS) wake();
    }

    private void wake() {
        int n = count;
        count = 0;
        for (int i = 0; i < n; i++) {
            EventLoop loop = asleep[i];
            asleep[i] = null;
            try {
                loop.execute(WAKE);
            } catch (java.util.concurrent.RejectedExecutionException ignored) {
                // 닫힌 루프 — 보낼 곳이 없다
            }
        }
    }
}
