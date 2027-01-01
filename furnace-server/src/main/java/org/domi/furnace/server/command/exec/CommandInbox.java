// 다른 스레드에서 온 최상위 명령(콘솔·RCON·채팅·표지판·플러그인)이 전역 스레드로 들어가는 문. 들어온 순서대로 돌린다.
// 이미 줄 서 있는 명령은 한 묶음으로 잇는다: 만진 region 을 명령마다 놓지 않고 묶음 끝까지 쥔다(CommandHold). 바닐라·Paper 는 밀린 콘솔 줄을 한 틱 안에서
// 이어 돌리고 그 사이에 월드가 움직이지 않는다. 명령마다 놓으면 바쁜 region 은 놓자마자 다음 틱을 시작하고 다음 명령이 그 틱을 다시 기다린다 —
// 명령 하나에 틱 하나씩 걸려, 붐비는 스폰에서 사람 650명을 /tp 로 옮기면 전역 스레드가 (틱 시간 × 650)만큼 멈췄다.
// 묶음은 시작할 때 줄 서 있던 만큼만이다 — 도는 동안 온 것은 다음 묶음이고, 그 사이에 region 과 전역 틱이 돈다.
package org.domi.furnace.server.command.exec;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import org.domi.furnace.api.sched.TaskScheduler;
import org.domi.furnace.server.world.CommandDrainGate;
import org.domi.furnace.server.world.CommandHold;

public final class CommandInbox {

    private record Item(Runnable task, CompletableFuture<Void> done) {}

    private final TaskScheduler global;
    private final ConcurrentLinkedQueue<Item> items = new ConcurrentLinkedQueue<>();
    /** 넣었지만 아직 묶음으로 끝내지 않은 수. 0 에서 올린 쪽이 전역 스레드를 깨운다. */
    private final AtomicInteger size = new AtomicInteger();

    public CommandInbox(TaskScheduler global) { this.global = global; }

    /**
     * task 를 전역 스레드의 다음 묶음에서 돌린다. 돌려주는 future 는 task 가 돌아오면 완료되고, 던졌으면 CompletionException 으로 실패한다
     * (전역 스케줄러의 execute 와 같다). 전역 스레드가 닫혔으면 RejectedExecutionException.
     */
    public CompletableFuture<Void> execute(Runnable task) {
        Item it = new Item(task, new CompletableFuture<>());
        items.add(it);
        if (size.getAndIncrement() == 0) {
            try {
                global.execute(this::runBatch);
            } catch (RejectedExecutionException e) {
                for (Item left; (left = items.poll()) != null; ) {   // 그 사이 뒤에 선 것도 돌 곳이 없다
                    size.decrementAndGet();
                    if (left != it) left.done().completeExceptionally(e);
                }
                throw e;
            }
        }
        return it.done();
    }

    private void runBatch() {
        int n = size.get();
        CommandHold hold = n > 1 ? CommandHold.open() : null;   // 하나뿐이면 명령 큐가 스스로 쥔다
        try {
            for (int i = 0; i < n; i++) {
                Item it = items.poll();
                if (it == null) break;
                run(it);
            }
        } finally {
            if (hold != null) hold.close();
            if (size.addAndGet(-n) > 0) again();
        }
    }

    private void again() {
        try {
            global.execute(this::runBatch);
        } catch (RejectedExecutionException e) {
            for (Item left; (left = items.poll()) != null; ) left.done().completeExceptionally(e);
        }
    }

    private static void run(Item it) {
        Throwable failed = null;
        try {
            // 명령 범위 안에서: 이벤트 처리기가 region 에 보내고 기다리는 작업도 쥔 region 이면 그 자리에서 돈다
            CommandDrainGate.inCommandScope(it.task());
            CommandHold.drain();
        } catch (Throwable t) {
            failed = t;
        }
        if (failed == null) it.done().complete(null);
        else it.done().completeExceptionally(failed instanceof CompletionException ? failed : new CompletionException(failed));
    }
}
