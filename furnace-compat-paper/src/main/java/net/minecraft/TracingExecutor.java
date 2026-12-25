package net.minecraft;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 이름 붙인 실행기(Mojang 이름 shim, 1.21.3). 바닐라는 Tracy 측정기가 붙어 있을 때만 작업을 측정 구간으로 감싸고, 아니면 받은 실행기를 그대로 쓴다.
 * 서버에는 측정기가 없으므로 감싸지 않는 쪽만 옮겼다.
 */
public record TracingExecutor(ExecutorService service) implements Executor {

    public Executor forName(String name) { return service; }

    @Override
    public void execute(Runnable task) { service.execute(task); }

    public void shutdownAndAwait(long timeout, TimeUnit unit) {
        service.shutdown();
        boolean done;
        try {
            done = service.awaitTermination(timeout, unit);
        } catch (InterruptedException e) {
            done = false;
        }
        if (!done) service.shutdownNow();
    }
}
