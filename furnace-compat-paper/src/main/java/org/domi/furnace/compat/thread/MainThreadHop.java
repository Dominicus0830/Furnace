// 틱 스레드 밖에서 부른 Bukkit 동기 이벤트를 전역 스레드("주 스레드")로 넘겨 돌리고, 끝날 때까지 기다렸다 돌아온다
// (도미니코 결정 2026-12-05 "성공, 주 스레드로 넘겨 처리" — docs/user-todo/entries/2026-12-04-sync-event-off-tick-thread.md).
// Paper 는 이 경우 IllegalStateException 으로 거절한다. Furnace 는 거절하지 않고 처리기를 Paper 가 보장하는 스레드(주 스레드)에서 돌린다 —
// 부른 쪽은 예외 없이 결과(취소 여부·바뀐 값)를 받고, 처리기는 주 스레드라고 믿고 월드·엔티티를 만져도 된다(region 빌림 구간 안).
//
// 막다른 길 대비: 전역 스레드가 이 스레드를 기다리고 있으면(전역 작업이 비동기 결과를 막고 기다림) 넘긴 일이 영영 돌지 않는다.
// 그래서 한도(기본 5초, furnace.compat.syncHopWaitMillis) 안에 전역이 일을 잡지 않으면 일을 거둬들이고 Paper 와 같은 예외로 끝낸다.
// 종료 중이면 Paper 처럼 그 자리에서 돌린다. 전역이 이미 잡은 일은 끝날 때까지 기다린다(두 번 돌지 않는다).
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

    private MainThreadHop() {}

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
        AtomicBoolean claimed = new AtomicBoolean();
        CompletableFuture<Void> done = new CompletableFuture<>();
        s.scheduler().global().execute(() -> {
            if (!claimed.compareAndSet(false, true)) return;   // 부른 쪽이 거둬들였다
            try (var main = PrimaryThread.enter()) {
                work.run();
                done.complete(null);
            } catch (Throwable t) {
                done.completeExceptionally(t);
            }
        });
        long waitNanos = TimeUnit.MILLISECONDS.toNanos(Long.getLong("furnace.compat.syncHopWaitMillis", 5000));   // 넘기는 길에서만 읽는다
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
                        org.slf4j.LoggerFactory.getLogger("Furnace").warn(CompatLang.t("compat.sync-event-hop-timeout", eventName, Thread.currentThread().getName(),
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
