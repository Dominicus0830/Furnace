// 아직 월드에 없는 엔티티의 스케줄러 작업(Paper EntityScheduler: 엔티티가 틱을 돌 때만 돈다 — 월드 밖 엔티티는 틱이 없어 넣은 뒤에야 돈다).
// 넣기 전에는 예약만 쌓아 두고, 넣으면 서버 엔티티의 스케줄러로 넘긴다(지연은 넣은 때부터 센다 — Paper 의 엔티티 틱 수와 같다).
// 넣지 않고 지우면 Paper 의 retire 처럼 남은 작업의 retired 콜백을 지운 스레드에서 바로 부른다.
package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.compat.sched.CompatTask;

public final class DeferredEntityTasks {

    private static final System.Logger LOG = System.getLogger("FurnaceCompat");

    private final List<Entry> pending = new ArrayList<>();
    private boolean retired;
    private Entity target;

    /** 예약 하나(넣을 때 서버 엔티티로 시작한다). */
    private static final class Entry {
        final FurnacePlugin owner;
        final boolean repeating;
        final Function<Entity, CompatTask> start;
        final Runnable retiredCallback;
        boolean cancelled;
        boolean done;
        volatile CompatTask inner;

        Entry(FurnacePlugin owner, boolean repeating, Function<Entity, CompatTask> start, Runnable retiredCallback) {
            this.owner = owner;
            this.repeating = repeating;
            this.start = start;
            this.retiredCallback = retiredCallback;
        }
    }

    /**
     * 예약을 쌓는다. 돌려줌: 취소·상태를 묻는 손잡이(이미 지워졌으면 null). {@code start} 가 null 을 돌려주는 작업(execute)도 쌓이고, 그 손잡이는 쓰이지 않는다.
     * 넣은 뒤에 불리면 그 자리에서 시작한다.
     */
    public CompatTask add(FurnacePlugin owner, boolean repeating, Function<Entity, CompatTask> start, Runnable retiredCallback) {
        Entry e = new Entry(owner, repeating, start, retiredCallback);
        Entity now;
        synchronized (this) {
            if (retired) return null;
            now = target;
            if (now == null) pending.add(e);
        }
        if (now != null) e.inner = start.apply(now);
        return new Handle(e);
    }

    /**
     * 엔티티가 월드에 들어갔다: 쌓인 예약을 쌓은 순서대로 서버 엔티티의 스케줄러로 넘긴다(취소한 것은 빼고). 취소 확인과 시작을 한 잠금 안에서 해서
     * 그 사이 {@code cancel()} 이 성공을 돌려주고도 작업이 도는 일이 없다(시작은 서버 스케줄러에 넣기만 한다 — 플러그인 코드를 부르지 않는다).
     * 하나가 던져도 나머지는 넘긴다(던진 것은 기록만 한다).
     */
    public void forwardTo(Entity added) {
        List<Entry> run;
        synchronized (this) {
            if (retired || target != null) return;
            target = added;
            run = new ArrayList<>(pending);
            pending.clear();
        }
        for (Entry e : run) {
            try {
                synchronized (this) {
                    if (e.cancelled) continue;
                    e.inner = e.start.apply(added);
                }
            } catch (RuntimeException ex) {
                LOG.log(System.Logger.Level.ERROR, "could not hand a scheduled entity task over to the added entity: " + ex, ex);
            }
        }
    }

    /** 넣지 않고 지웠다(Paper retire): 남은 작업의 retired 콜백을 부르고 더 받지 않는다. 한 번만. */
    public void retire() {
        List<Entry> left;
        synchronized (this) {
            if (retired || target != null) return;
            retired = true;
            left = new ArrayList<>(pending);
            pending.clear();
            for (Entry e : left) e.done = true;
        }
        for (Entry e : left) {
            if (e.cancelled || e.retiredCallback == null) continue;
            try {
                e.retiredCallback.run();
            } catch (RuntimeException ex) {
                LOG.log(System.Logger.Level.ERROR, "entity scheduler retired callback failed: " + ex, ex);
            }
        }
    }

    private final class Handle implements CompatTask {
        private final Entry e;

        Handle(Entry e) { this.e = e; }

        @Override public FurnacePlugin owner() { return e.owner; }

        @Override public boolean isRepeating() { return e.repeating; }

        @Override
        public boolean isCancelled() {
            CompatTask in = e.inner;
            if (in != null) return in.isCancelled();
            synchronized (DeferredEntityTasks.this) { return e.cancelled; }
        }

        @Override
        public ExecutionState state() {
            CompatTask in = e.inner;
            if (in != null) return in.state();
            synchronized (DeferredEntityTasks.this) { return e.cancelled || e.done ? ExecutionState.CANCELLED : ExecutionState.IDLE; }
        }

        @Override
        public CancelledState cancel() {
            CompatTask in = e.inner;
            if (in != null) return in.cancel();
            synchronized (DeferredEntityTasks.this) {
                if (e.cancelled || e.done) return e.repeating ? CancelledState.NEXT_RUNS_CANCELLED_ALREADY : CancelledState.CANCELLED_ALREADY;
                e.cancelled = true;
                return CancelledState.CANCELLED_BY_CALLER;
            }
        }
    }
}
