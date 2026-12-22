package org.domi.furnace.compat.nms;

import java.util.AbstractQueue;
import java.util.Collections;
import java.util.Iterator;
import java.util.Objects;
import java.util.concurrent.Executor;

/** {@code MinecraftServer.processQueue}: 넣는 즉시 실행기로 넘겨 늘 비어 보이는 대기열. */
public final class NmsProcessQueue extends AbstractQueue<Runnable> {

    private final Executor executor;

    public NmsProcessQueue(Executor executor) { this.executor = executor; }

    @Override
    public boolean offer(Runnable task) {
        executor.execute(Objects.requireNonNull(task, "task"));
        return true;
    }

    @Override
    public Runnable poll() { return null; }

    @Override
    public Runnable peek() { return null; }

    @Override
    public Iterator<Runnable> iterator() { return Collections.emptyIterator(); }

    @Override
    public int size() { return 0; }
}
