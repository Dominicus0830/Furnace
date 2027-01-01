package co.aikar.timings;

import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

/** Paper API {@code TimedEventExecutor}. 시간 측정이 꺼져 있어 그대로 넘긴다. */
public class TimedEventExecutor implements EventExecutor {
    private final EventExecutor executor;

    public TimedEventExecutor(EventExecutor executor, Plugin plugin, java.lang.reflect.Method method, Class<? extends Event> eventClass) {
        this.executor = executor;
    }

    @Override
    public void execute(Listener listener, Event event) throws EventException { executor.execute(listener, event); }

    @Override
    public String toString() { return "TimedEventExecutor['" + executor + "']"; }
}
