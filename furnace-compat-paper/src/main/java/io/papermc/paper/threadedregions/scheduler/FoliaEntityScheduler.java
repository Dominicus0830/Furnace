package io.papermc.paper.threadedregions.scheduler;

import java.util.function.Consumer;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.plugin.Plugin;
import org.domi.furnace.compat.paper.CompatPaperSchedulers;

/** Paper FoliaEntityScheduler — Furnace 의 엔티티 스케줄러(Entity#getScheduler 와 같은 길)에 넘긴다. */
public final class FoliaEntityScheduler implements EntityScheduler {
    private final CraftEntity entity;

    public FoliaEntityScheduler(CraftEntity entity) { this.entity = entity; }

    private EntityScheduler delegate() { return CompatPaperSchedulers.entity(entity); }

    @Override
    public boolean execute(Plugin plugin, Runnable run, Runnable retired, long delay) {
        return delegate().execute(plugin, run, retired, delay);
    }

    @Override
    public ScheduledTask run(Plugin plugin, Consumer<ScheduledTask> task, Runnable retired) {
        return delegate().run(plugin, task, retired);
    }

    @Override
    public ScheduledTask runDelayed(Plugin plugin, Consumer<ScheduledTask> task, Runnable retired, long delayTicks) {
        return delegate().runDelayed(plugin, task, retired, delayTicks);
    }

    @Override
    public ScheduledTask runAtFixedRate(Plugin plugin, Consumer<ScheduledTask> task, Runnable retired, long initialDelayTicks, long periodTicks) {
        return delegate().runAtFixedRate(plugin, task, retired, initialDelayTicks, periodTicks);
    }
}
