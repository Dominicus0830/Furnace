package org.domi.furnace.compat.nms;

import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor;
import ca.spottedleaf.concurrentutil.executor.standard.PrioritisedExecutor.Priority;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.server.level.ServerLevel;

/**
 * 레벨 하나의 moonrise 청크 작업 줄({@code ChunkTaskScheduler.scheduleChunkTask}). Paper 는 주 스레드 한 곳에서 돌리지만 Furnace 는 그 청크의 주인 region 스레드에서(자리가
 * 없는 일은 전역 스레드의 주 스레드 구간에서) 돌린다. 한 스레드가 맡은 일끼리는 Paper 처럼 우선순위가 높은 것부터, 같으면 넣은 차례다.
 */
public final class NmsChunkTasks {

    private final ServerLevel level;
    private final List<Task> pending = new ArrayList<>();
    private long ids;

    public NmsChunkTasks(ServerLevel level) { this.level = level; }

    /** 그 청크의 일을 만든다({@code queue} 전에는 돌지 않는다). */
    public PrioritisedExecutor.PrioritisedTask create(int x, int z, Runnable run, Priority priority) { return new Task(run, priority, true, x, z); }

    /** 그 청크의 일을 만들어 바로 넣는다. */
    public PrioritisedExecutor.PrioritisedTask queue(int x, int z, Runnable run, Priority priority) { return queued(new Task(run, priority, true, x, z)); }

    /** 자리가 없는 일을 만들어 바로 넣는다. */
    public PrioritisedExecutor.PrioritisedTask queue(Runnable run, Priority priority) { return queued(new Task(run, priority, false, 0, 0)); }

    private static Task queued(Task t) {
        t.queue();
        return t;
    }

    /** 지금 스레드가 맡은 가장 앞선 일 하나를 돌린다. 없으면 거짓. */
    public boolean runOne() {
        Task best = null;
        synchronized (pending) {
            for (Task t : pending) {
                if ((best == null || t.priority.isHigherPriority(best.priority)) && t.mine()) best = t;
            }
        }
        if (best == null) return false;
        best.execute();
        return true;
    }

    /**
     * 조건이 참이 될 때까지 지금 스레드가 맡은 일을 돌린다. 틱 스레드에서 돌릴 일이 다 떨어졌는데도 거짓이면, 이 스레드가 해야 할 일을 기다리는 교착이 될 수 있어
     * 예외를 던진다({@code BlockableEventLoop#managedBlock} 과 같다). 틱 스레드가 아니면 Paper 처럼 그냥 기다린다.
     */
    public void runUntil(BooleanSupplier done) {
        while (!done.getAsBoolean()) {
            if (runOne()) continue;
            level.getServer().managedBlock(done);
            return;
        }
    }

    private final class Task implements PrioritisedExecutor.PrioritisedTask {

        private final boolean placed;
        private final int x, z;
        private Runnable run;
        private long id = -1L;
        private volatile Priority priority;

        Task(Runnable run, Priority priority, boolean placed, int x, int z) {
            check(priority);
            this.run = run;
            this.priority = priority;
            this.placed = placed;
            this.x = x;
            this.z = z;
        }

        boolean mine() { return placed ? io.papermc.paper.util.TickThread.isTickThreadFor(level, x, z) : org.bukkit.Bukkit.isPrimaryThread(); }

        @Override
        public boolean queue() {
            synchronized (pending) {
                if (priority == Priority.COMPLETING || id != -1L) return false;
                id = ids++;
                pending.add(this);
            }
            if (placed) NmsChunkLoads.runAtChunk(level, x, z, this::arrived);
            else NmsChunkLoads.onPrimary(this::arrived);
            return true;
        }

        /** 이 일의 차례가 주인 스레드에 왔다: 더 급한 일을 먼저 돌리고, 이 일이 끝날 때까지 이어 간다. */
        private void arrived() {
            while (priority != Priority.COMPLETING) {
                if (!runOne()) return;
            }
        }

        private Runnable take() {
            synchronized (pending) {
                if (priority == Priority.COMPLETING) return null;
                priority = Priority.COMPLETING;
                if (id != -1L) pending.remove(this);
                Runnable r = run;
                run = null;
                return r;
            }
        }

        @Override
        public boolean cancel() { return take() != null; }

        @Override
        public boolean execute() {
            Runnable r = take();
            if (r == null) return false;
            try {
                r.run();
            } catch (Throwable t) {   // 한 플러그인의 일이 다른 일과 틱을 막지 않는다
                org.slf4j.LoggerFactory.getLogger("FurnaceCompat").error(org.domi.furnace.compat.i18n.CompatLang.t("compat.chunk-task.failed", level.getWorld().getName()), t);
            }
            return true;
        }

        @Override
        public Priority getPriority() { return priority; }

        @Override
        public boolean setPriority(Priority to) {
            check(to);
            synchronized (pending) {
                if (priority == Priority.COMPLETING) return false;
                priority = to;
                return true;
            }
        }

        @Override
        public boolean raisePriority(Priority to) {
            check(to);
            synchronized (pending) {
                if (priority == Priority.COMPLETING) return false;
                priority = Priority.max(priority, to);
                return true;
            }
        }

        @Override
        public boolean lowerPriority(Priority to) {
            check(to);
            synchronized (pending) {
                if (priority == Priority.COMPLETING) return false;
                priority = Priority.min(priority, to);
                return true;
            }
        }
    }

    private static void check(Priority priority) {
        if (!Priority.isValidPriority(priority)) throw new IllegalArgumentException("Invalid priority " + priority);
    }
}
