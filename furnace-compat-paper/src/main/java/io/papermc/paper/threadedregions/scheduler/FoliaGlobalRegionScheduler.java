package io.papermc.paper.threadedregions.scheduler;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicIntegerFieldUpdater;
import java.util.function.Consumer;
import java.util.logging.Level;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.Plugin;

/**
 * Paper 의 전역 스케줄러: 틱마다 {@link #tick()} 을 부르는 쪽이 작업을 돌린다. 플러그인이 새로 만든 것은 Paper 처럼 스스로 도는 표를 갖고,
 * 서버의 것({@code CraftServer#getGlobalRegionScheduler})은 이 클래스를 상속해 Furnace 전역 스케줄러로 잇는다(CompatPaperSchedulers).
 */
public class FoliaGlobalRegionScheduler implements GlobalRegionScheduler {

    private final Object stateLock = new Object();
    private final Map<Long, List<GlobalScheduledTask>> tasksByDeadline = new HashMap<>();
    private long tickCount;

    public void tick() {
        List<GlobalScheduledTask> due;
        synchronized (stateLock) {
            due = tasksByDeadline.remove(++tickCount);
        }
        if (due != null) for (GlobalScheduledTask t : due) t.run();
    }

    @Override
    public void execute(Plugin plugin, Runnable run) {
        notNull(plugin, "Plugin may not be null");
        notNull(run, "Runnable may not be null");
        run(plugin, t -> run.run());
    }

    @Override
    public ScheduledTask run(Plugin plugin, Consumer<ScheduledTask> task) { return runDelayed(plugin, task, 1); }

    @Override
    public ScheduledTask runDelayed(Plugin plugin, Consumer<ScheduledTask> task, long delayTicks) {
        notNull(plugin, "Plugin may not be null");
        notNull(task, "Task may not be null");
        if (delayTicks <= 0) throw new IllegalArgumentException("Delay ticks may not be <= 0");
        return add(plugin, task, delayTicks, -1L);
    }

    @Override
    public ScheduledTask runAtFixedRate(Plugin plugin, Consumer<ScheduledTask> task, long initialDelayTicks, long periodTicks) {
        notNull(plugin, "Plugin may not be null");
        notNull(task, "Task may not be null");
        if (initialDelayTicks <= 0) throw new IllegalArgumentException("Initial delay ticks may not be <= 0");
        if (periodTicks <= 0) throw new IllegalArgumentException("Period ticks may not be <= 0");
        return add(plugin, task, initialDelayTicks, periodTicks);
    }

    @Override
    public void cancelTasks(Plugin plugin) {
        notNull(plugin, "Plugin may not be null");
        List<GlobalScheduledTask> own = new ArrayList<>();
        synchronized (stateLock) {
            for (List<GlobalScheduledTask> l : tasksByDeadline.values()) for (GlobalScheduledTask t : l) if (t.plugin == plugin) own.add(t);
        }
        own.forEach(GlobalScheduledTask::cancel);
    }

    // Paper 의 Validate.notNull 과 같은 예외·문구
    private static void notNull(Object o, String message) {
        if (o == null) throw new NullPointerException(message);
    }

    private ScheduledTask add(Plugin plugin, Consumer<ScheduledTask> task, long delay, long period) {
        if (!plugin.isEnabled()) throw new IllegalPluginAccessException("Plugin attempted to register task while disabled");
        GlobalScheduledTask t = new GlobalScheduledTask(plugin, period, task);
        scheduleInternal(t, delay);
        if (!plugin.isEnabled()) t.cancel();   // 넣는 사이에 꺼졌다
        return t;
    }

    private void scheduleInternal(GlobalScheduledTask task, long delay) {
        synchronized (stateLock) {
            tasksByDeadline.computeIfAbsent(tickCount + delay, k -> new ArrayList<>()).add(task);
        }
    }

    private final class GlobalScheduledTask implements ScheduledTask, Runnable {
        private static final int IDLE = 0, EXECUTING = 1, EXECUTING_CANCELLED = 2, FINISHED = 3, CANCELLED = 4;
        private static final AtomicIntegerFieldUpdater<GlobalScheduledTask> STATE = AtomicIntegerFieldUpdater.newUpdater(GlobalScheduledTask.class, "state");

        private final Plugin plugin;
        private final long repeatDelay;
        private Consumer<ScheduledTask> run;
        private volatile int state;

        private GlobalScheduledTask(Plugin plugin, long repeatDelay, Consumer<ScheduledTask> run) {
            this.plugin = plugin;
            this.repeatDelay = repeatDelay;
            this.run = run;
        }

        private int getStateVolatile() { return state; }

        private void setStateVolatile(int value) { state = value; }

        /** 바꾸기 전의 값(expect 와 같으면 바꿨다). */
        private int compareAndExchangeStateVolatile(int expect, int update) {
            while (true) {
                if (STATE.compareAndSet(this, expect, update)) return expect;
                int now = state;
                if (now != expect) return now;
            }
        }

        @Override
        public void run() {
            if (compareAndExchangeStateVolatile(IDLE, EXECUTING) != IDLE) return;   // 취소됐다
            try {
                run.accept(this);
            } catch (Throwable e) {
                plugin.getLogger().log(Level.WARNING, "Global task for " + plugin.getDescription().getFullName() + " generated an exception", e);
            } finally {
                if (!isRepeatingTask()) setStateVolatile(FINISHED);
                if (isRepeatingTask() && compareAndExchangeStateVolatile(EXECUTING, IDLE) == EXECUTING) scheduleInternal(this, repeatDelay);
                else run = null;
            }
        }

        @Override
        public Plugin getOwningPlugin() { return plugin; }

        @Override
        public boolean isRepeatingTask() { return repeatDelay > 0; }

        @Override
        public CancelledState cancel() {
            while (true) {
                switch (getStateVolatile()) {
                    case IDLE -> {
                        if (compareAndExchangeStateVolatile(IDLE, CANCELLED) != IDLE) continue;
                        run = null;
                        return CancelledState.CANCELLED_BY_CALLER;
                    }
                    case EXECUTING -> {
                        if (!isRepeatingTask()) return CancelledState.RUNNING;
                        if (compareAndExchangeStateVolatile(EXECUTING, EXECUTING_CANCELLED) == EXECUTING) return CancelledState.NEXT_RUNS_CANCELLED;
                    }
                    case EXECUTING_CANCELLED -> { return CancelledState.NEXT_RUNS_CANCELLED_ALREADY; }
                    case FINISHED -> { return CancelledState.ALREADY_EXECUTED; }
                    default -> { return CancelledState.CANCELLED_ALREADY; }
                }
            }
        }

        @Override
        public ExecutionState getExecutionState() {
            return switch (getStateVolatile()) {
                case IDLE -> ExecutionState.IDLE;
                case EXECUTING -> ExecutionState.RUNNING;
                case EXECUTING_CANCELLED -> ExecutionState.CANCELLED_RUNNING;
                case FINISHED -> ExecutionState.FINISHED;
                default -> ExecutionState.CANCELLED;
            };
        }
    }
}
