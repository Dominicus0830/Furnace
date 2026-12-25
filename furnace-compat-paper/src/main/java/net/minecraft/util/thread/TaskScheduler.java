package net.minecraft.util.thread;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/** 작업을 받는 쪽(Mojang 이름 shim, 1.21.2 부터 ProcessorHandle 대신). */
public interface TaskScheduler<R extends Runnable> extends AutoCloseable {

    String name();

    void schedule(R task);

    @Override
    default void close() {}

    R wrapRunnable(Runnable task);

    default <Source> CompletableFuture<Source> scheduleWithResult(Consumer<CompletableFuture<Source>> work) {
        CompletableFuture<Source> future = new CompletableFuture<>();
        schedule(wrapRunnable(() -> work.accept(future)));
        return future;
    }

    static TaskScheduler<Runnable> wrapExecutor(String name, Executor executor) {
        return new TaskScheduler<>() {
            @Override
            public String name() { return name; }

            @Override
            public void schedule(Runnable task) { executor.execute(task); }

            @Override
            public Runnable wrapRunnable(Runnable task) { return task; }

            @Override
            public String toString() { return name; }
        };
    }
}
