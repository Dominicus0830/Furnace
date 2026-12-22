// 틱 스레드 밖에서 부른 Bukkit 동기 이벤트를 전역 스레드("주 스레드")로 넘겨 돌리고, 끝날 때까지 기다렸다 돌아온다
// (도미니코 결정 2026-12-05 "성공, 주 스레드로 넘겨 처리" — docs/user-todo/entries/2026-12-04-sync-event-off-tick-thread.md).
// Paper 는 이 경우 IllegalStateException 으로 거절한다. Furnace 는 거절하지 않고 처리기를 Paper 가 보장하는 스레드(주 스레드)에서 돌린다 —
// 부른 쪽은 예외 없이 결과(취소 여부·바뀐 값)를 받고, 처리기는 주 스레드라고 믿고 월드·엔티티를 만져도 된다(region 빌림 구간 안).
//
// 막다른 길 대비: 전역 스레드가 이 스레드를 기다리고 있으면(전역 작업이 비동기 결과를 막고 기다림) 넘긴 일이 영영 돌지 않는다.
// 그래서 한도(기본 5초, furnace.compat.syncHopWaitMillis) 안에 전역이 일을 잡지 않으면 일을 거둬들이고 Paper 와 같은 예외로 끝낸다.
// region 스레드가 부른 쪽을 기다리는데 처리기가 그 region 을 만지면 빌림도 같은 한도에서 포기해 처리기 안에서 ThreadOwnershipException 이 난다(멈추지 않는다).
// 종료 중이면 Paper 처럼 그 자리에서 돌린다. 전역이 이미 잡은 일은 끝날 때까지 기다린다(두 번 돌지 않는다).
// 부른 스레드가 잠금(synchronized 모니터·ReentrantLock 등)을 쥐고 있으면 넘기지 않고 Paper 와 같은 예외로 끝낸다 — 전역에서 도는 처리기가 그 잠금을
// 기다리면 전역이 일을 잡은 뒤라 한도도 듣지 않아 서버 전체가 멈춘다. Paper 에서도 실패하는 호출이라 Paper 보다 나빠지지 않는다(PR 706 재검토 필수 1).
package org.domi.furnace.compat.thread;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.i18n.CompatLang;

public final class MainThreadHop {

    private static final long POLL_MILLIS = 50;

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    private MainThreadHop() {}

    /**
     * 지금 스레드가 쥔 잠금(모니터·동기화 도구)을 사람이 읽을 꼴로, 없으면 null. 넘기는 드문 길에서만 부른다(수십 마이크로초 — 넘기기는 원래 한 틱을 기다린다).
     * 정보를 못 얻으면(지원 안 함·가상 스레드) 넘기지 않는 쪽이 안전하므로 "알 수 없음"을 돌려준다.
     */
    static String heldLocks() {
        try {
            var mx = java.lang.management.ManagementFactory.getThreadMXBean();
            var info = mx.getThreadInfo(new long[] {Thread.currentThread().threadId()}, mx.isObjectMonitorUsageSupported(), mx.isSynchronizerUsageSupported());
            if (info.length == 0 || info[0] == null || !mx.isObjectMonitorUsageSupported() || !mx.isSynchronizerUsageSupported()) return "unknown";
            StringBuilder b = new StringBuilder();
            for (var m : info[0].getLockedMonitors()) b.append(b.isEmpty() ? "" : ", ").append(m.getClassName());
            for (var l : info[0].getLockedSynchronizers()) {
                // 실행기 일꾼이 작업을 도는 동안 쥐는 자기 잠금 — 다른 스레드는 tryLock 으로만 건드려(유휴 일꾼 깨우기) 기다리지 않는다. 비동기 작업은 모두 이 안에서 돈다
                if (l.getClassName().equals("java.util.concurrent.ThreadPoolExecutor$Worker")) continue;
                b.append(b.isEmpty() ? "" : ", ").append(l.getClassName());
            }
            return b.isEmpty() ? null : b.toString();
        } catch (RuntimeException e) {
            return "unknown";
        }
    }

    /**
     * work 를 전역 스레드에서(주 스레드 표시·region 빌림 구간 안) 돌리고 끝날 때까지 기다린다. work 가 던진 예외는 그대로 다시 던진다.
     * 서버가 없으면 그 자리에서 돌린다. eventName 은 한도를 넘겼을 때의 예외 문구(Paper 와 같은 꼴)에 쓴다.
     */
    public static void run(String eventName, Runnable work) {
        Furnace s = Furnace.serverOrNull();
        if (s == null) {
            work.run();
            return;
        }
        String held = heldLocks();
        if (held != null) {
            LOG.warn(CompatLang.t("compat.sync-event-hop-locked", eventName, Thread.currentThread().getName(), held));
            throw new IllegalStateException(eventName + " may only be triggered synchronously.");
        }
        long waitMillis = Long.getLong("furnace.compat.syncHopWaitMillis", 5000);   // 넘기는 길에서만 읽는다
        AtomicBoolean claimed = new AtomicBoolean();
        CompletableFuture<Void> done = new CompletableFuture<>();
        try {
            var global = s.scheduler().global();
            global.execute(() -> {
                if (!claimed.compareAndSet(false, true)) return;   // 부른 쪽이 거둬들였다
                // region 빌림을 넘기기 한도로 먼저 연다(안쪽 enter 는 겹쳐 열 뿐): 그 region 스레드가 부른 쪽(Future 등)을 막고 기다리는 중이면
                // 빌림 장치가 알아챌 수 없어, 보통 한도(60초)가 아니라 이 한도에서 포기해야 전역 스레드가 오래 멈추지 않는다
                try (var access = global.openRegionAccess(waitMillis); var main = PrimaryThread.enter()) {
                    work.run();
                    done.complete(null);
                } catch (Throwable t) {
                    done.completeExceptionally(t);
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException closed) {   // 스케줄러가 닫혔다
            if (s.isStopping()) {
                work.run();
                return;
            }
            throw new IllegalStateException(eventName + " may only be triggered synchronously.", closed);
        }
        long waitNanos = TimeUnit.MILLISECONDS.toNanos(waitMillis);
        long deadline = System.nanoTime() + waitNanos;
        boolean interrupted = false;
        try {
            while (true) {
                try {
                    done.get(POLL_MILLIS, TimeUnit.MILLISECONDS);
                    return;
                } catch (TimeoutException waiting) {
                    boolean stopping = s.isStopping();
                    if ((stopping || System.nanoTime() - deadline > 0) && claimed.compareAndSet(false, true)) {
                        if (stopping) {   // Paper: 종료 중에는 어느 스레드에서나 돈다
                            work.run();
                            return;
                        }
                        LOG.warn(CompatLang.t("compat.sync-event-hop-timeout", eventName, Thread.currentThread().getName(),
                                TimeUnit.NANOSECONDS.toMillis(waitNanos)));
                        throw new IllegalStateException(eventName + " may only be triggered synchronously.");
                    }
                } catch (InterruptedException e) {
                    interrupted = true;   // 넘긴 일이 돌고 있을 수 있어 끝까지 기다린다(한도는 그대로)
                } catch (ExecutionException e) {
                    Throwable c = e.getCause();
                    if (c instanceof RuntimeException r) throw r;
                    if (c instanceof Error err) throw err;
                    throw new IllegalStateException(c);
                }
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }
}
