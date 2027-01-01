package io.papermc.paper.util;

import java.util.concurrent.atomic.AtomicInteger;
import org.slf4j.LoggerFactory;

/** Paper ServerWorkerThread: 이름이 "Worker-Main-n" 인 데몬 일꾼 스레드(번호는 1 부터, 우선순위 5 + priorityModifier). */
public class ServerWorkerThread extends Thread {

    private static final AtomicInteger threadId = new AtomicInteger(1);

    public ServerWorkerThread(Runnable target, String poolName, int priorityModifier) {
        super(target, "Worker-" + poolName + "-" + threadId.getAndIncrement());
        setPriority(Thread.NORM_PRIORITY + priorityModifier);
        setDaemon(true);
        setUncaughtExceptionHandler((thread, throwable) ->
                LoggerFactory.getLogger(ServerWorkerThread.class).error(String.format("Caught exception in thread %s", thread), throwable));
    }
}
