// 한 최상위 명령(또는 함수)의 실행 큐. 덱 + 새 항목 버퍼(역순으로 덱 앞에). 함수 안 실행 규칙(한도·호출 미루기·/return)은 FunctionRun(바닐라 1.20.1).
// Furnace 차이: region 결과를 기다려야 하면 큐를 멈추고(suspend) future 완료 시 전역 스레드에서 이어 간다(resume). 블로킹 대기는 없다.
// 전역 스레드 전용 — 공개 메서드는 소유 스레드를 assert 한다.
package org.domi.furnace.server.command.exec;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.domi.furnace.api.concurrent.ThreadOwner;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.function.CommandFunction;
import java.util.function.IntSupplier;
import org.domi.furnace.server.command.brigadier.ContextChain;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ExecutionContext {

    private static final Logger log = LoggerFactory.getLogger(ExecutionContext.class);
    private final IntSupplier chainLimit;
    private final ThreadOwner owner;
    private final Consumer<Runnable> globalHop;
    private final Duration deferredTimeout;
    private final Deque<CommandQueueEntry> commandQueue = new ArrayDeque<>();
    private final List<CommandQueueEntry> newTopCommands = new ArrayList<>();
    private int currentFrameDepth;
    /** 지금 도는 함수(함수 밖이면 null). */
    private FunctionRun functionRun;

    // ---- Furnace: 지연 결과·멈춤/재개
    private CompletableFuture<Integer> pendingDefer;
    /** pendingDefer 의 대기 한도(null = 컨텍스트 기본 deferredTimeout). */
    private Duration pendingDeferTimeout;
    private boolean running;
    private boolean suspended;
    private boolean finished;
    private long generation;
    /** 재개 때 완료 처리(body)를 돌리고 큐를 이어 가는 쪽. 기본은 그 자리에서 body 후 run(); CommandQueue 가 바꾼다(예외 처리·다음 컨텍스트). */
    private Consumer<Runnable> driver = body -> {
        body.run();
        run();
    };
    private final CompletableFuture<Void> done = new CompletableFuture<>();

    /**
     * @param chainLimit 함수 하나가 실행할 항목 수의 상한(게임 규칙 maxCommandChainLength) — 함수를 시작할 때 읽는다
     * @param globalHop 아무 스레드에서 불려도 작업을 전역 스레드로 넘기는 함수(완료 홉). 거부되면 조용히 버려야 한다.
     * @param deferredTimeout 지연 결과 하나를 기다리는 벽시계 한도(설계 §2.2: 5초)
     */
    public ExecutionContext(IntSupplier chainLimit, ThreadOwner owner, Consumer<Runnable> globalHop, Duration deferredTimeout) {
        this.chainLimit = chainLimit;
        this.owner = owner;
        this.globalHop = globalHop;
        this.deferredTimeout = deferredTimeout;
    }

    private void checkThread() {
        assert owner.isOwnerThread() : "ExecutionContext 는 전역 스레드 전용: " + Thread.currentThread().getName();
    }

    /** 최상위 명령 하나를 넣는다. */
    public static void queueInitialCommandExecution(ExecutionContext context, String commandInput, ContextChain<CommandSource> command,
                                                    CommandSource source) {
        queueInitialAction(context, new BuildContexts.TopLevel(commandInput, command, source));
    }

    /** 임의 항목을 넣는다. */
    public static void queueInitialAction(ExecutionContext context, EntryAction action) {
        context.queueNext(new CommandQueueEntry(new Frame(context.currentFrameDepth), action));
    }

    public void queueNext(CommandQueueEntry entry) {
        checkThread();
        newTopCommands.add(entry);
    }

    /** 새 항목 버퍼를 거치지 않고 덱 맨 앞에 놓는다. */
    void first(CommandQueueEntry entry) { commandQueue.addFirst(entry); }

    // ---------------------------------------------------------------- 함수 실행

    public FunctionRun functionRun() { return functionRun; }

    /** 새 함수 실행: 줄들 뒤에 끝 항목을 두고 큐 앞에 놓는다. */
    void startFunction(CommandFunction function, CommandSource source, FunctionRun.Done done) {
        checkThread();
        FunctionRun run = new FunctionRun(Math.max(0, chainLimit.getAsInt()));
        commandQueue.addFirst(new CommandQueueEntry(new Frame(-1), new FunctionRun.End(run, functionRun, done)));
        functionRun = run;
        pushLines(run, function, source, 0, function.entries().size());
        if (run.limit == 0) discardRun(run);
    }

    void restore(FunctionRun outer) { functionRun = outer; }

    void pushLines(FunctionRun run, CommandFunction function, CommandSource source, int depth, int room) {
        List<UnboundEntryAction> lines = function.entries();
        Frame frame = new Frame(depth);
        for (int i = Math.min(lines.size(), room) - 1; i >= 0; i--) {
            commandQueue.addFirst(new CommandQueueEntry(frame, new FunctionRun.Line(run, lines.get(i), source)));
            run.pending++;
        }
    }

    /** 함수 안에서 함수를 불렀다: 지금 줄이 끝난 뒤 돈다(대기 수가 한도에 차면 버린다). */
    void delayCall(CommandFunction function, CommandSource source) {
        if (functionRun.pending + functionRun.nested.size() < functionRun.limit) {
            functionRun.nested.add(new FunctionRun.Call(function, source, currentFrameDepth));
        }
    }

    /** /return. 함수 밖이면 아무 일도 없다(결과 값은 명령의 반환값으로 흐른다). */
    public void returnFromFunction(int value) {
        if (functionRun != null) functionRun.returnValue(value, currentFrameDepth);
    }

    /** 명령 실행 한 번의 결과(함수 줄의 반환값을 모은다 — 추적기용). */
    public void recordResult(boolean forked, boolean success, int result) {
        if (functionRun != null) functionRun.recordResult(forked, success, result);
    }

    /** run 의 남은 항목 중 깊이 depth 이상인 것을 앞에서부터 버린다. */
    void discardAtDepthOrHigher(FunctionRun run, int depth) {
        while (!commandQueue.isEmpty() && commandQueue.peek().frame().depth() >= depth) {
            commandQueue.removeFirst();
            run.pending--;
        }
    }

    /** 한도에 닿았다: run 의 끝 항목 앞까지 모두 버린다. */
    void discardRun(FunctionRun run) {
        newTopCommands.clear();
        while (!commandQueue.isEmpty()) {
            if (commandQueue.peek().action() instanceof FunctionRun.End end && end.run == run) return;
            commandQueue.removeFirst();
        }
    }

    /** 큐가 비거나 멈출(suspend) 때까지 돈다. 함수 줄에서 난 실행 중 예외는 그 줄만 끝낸다(바닐라 QueuedCommand.execute). */
    public void run() {
        checkThread();
        if (suspended || finished) return;
        running = true;
        try {
            pushNewCommands();
            while (true) {
                CommandQueueEntry entry = commandQueue.pollFirst();
                if (entry == null) break;
                currentFrameDepth = Math.max(0, entry.frame().depth());
                try {
                    entry.execute(this);
                } catch (RuntimeException e) {
                    if (functionRun == null) throw e;
                    if (tracer != null) tracer.onError(currentFrameDepth, String.valueOf(e.getMessage()));
                    log.debug("Function command failed", e);
                }
                if (suspended) return;   // 이 항목이 넣은 것은 재개 때 덱 앞에 넣는다
                pushNewCommands();
            }
            currentFrameDepth = 0;
            finish();
        } finally {
            running = false;
        }
    }

    private void pushNewCommands() {
        for (int i = newTopCommands.size() - 1; i >= 0; i--) commandQueue.addFirst(newTopCommands.get(i));
        newTopCommands.clear();
    }

    /** 명령 실행 추적기(/debug function). 없으면 null. */
    private TraceCallbacks tracer;

    public TraceCallbacks tracer() { return tracer; }

    public void tracer(TraceCallbacks tracer) { this.tracer = tracer; }

    public int frameDepth() { return currentFrameDepth; }

    // ---------------------------------------------------------------- 지연 결과

    /** 명령 본문(CommandSource.defer)이 결과 future 를 맡긴다. 한 실행에 한 번. */
    public void defer(CompletableFuture<Integer> future) { defer(future, null); }

    /**
     * 대기 한도를 따로 정한 지연 결과(null = 기본 deferredTimeout). region 왕복이 아니라 디스크를 기다리는 명령(/save-all) 처럼
     * 기본 5초보다 오래 걸리는 것이 정상인 경우에만 쓴다 — 그동안 뒤 명령은 FIFO 로 기다린다(바닐라는 서버 전체가 기다린다).
     */
    public void defer(CompletableFuture<Integer> future, Duration timeout) {
        checkThread();
        if (!running) throw new IllegalStateException("defer called outside a command body - nested helpers must use the ...Async variant");
        if (pendingDefer != null) throw new IllegalStateException("source.defer can be called only once per command execution");
        pendingDefer = future;
        pendingDeferTimeout = timeout;
    }

    /** ExecuteCommand 가 명령 본문 직후 꺼낸다(없으면 null). 한도는 {@link #takeDeferredTimeout} 으로 따로 꺼낸다. */
    public CompletableFuture<Integer> takeDeferred() {
        CompletableFuture<Integer> f = pendingDefer;
        pendingDefer = null;
        return f;
    }

    /** 방금 꺼낸 지연 결과의 대기 한도(정하지 않았으면 기본값). 꺼내면 지운다. */
    public Duration takeDeferredTimeout() {
        Duration t = pendingDeferTimeout;
        pendingDeferTimeout = null;
        return t != null ? t : deferredTimeout;
    }

    /**
     * 큐를 멈추고 f 의 완료(또는 타임아웃)를 기다린다. 완료는 어느 스레드에서 오든 전역으로 넘겨 onDone(값, 예외) 을 부른 뒤 큐를 이어 간다.
     * 세대 토큰: 멈춤마다 새 토큰을 발급하고, 토큰이 다르거나 이미 재개된 완료(타임아웃 뒤 늦은 완료 등)는 버린다.
     * 반환값은 이번 멈춤의 토큰.
     */
    public <T> long suspend(CompletableFuture<T> f, BiConsumer<T, Throwable> onDone) {
        return suspend(f, deferredTimeout, onDone);
    }

    /** 대기 한도를 정한 {@link #suspend(CompletableFuture, BiConsumer)}. */
    public <T> long suspend(CompletableFuture<T> f, Duration timeout, BiConsumer<T, Throwable> onDone) {
        checkThread();
        if (suspended) throw new IllegalStateException("context is already suspended");
        long token = ++generation;
        suspended = true;
        CompletableFuture<T> watched = f.copy();
        watched.orTimeout(timeout.toNanos(), TimeUnit.NANOSECONDS);
        watched.whenComplete((v, ex) -> globalHop.accept(() -> complete(token, () -> onDone.accept(v, ex))));
        return token;
    }

    /** 멈춘 컨텍스트의 완료 처리(전역 스레드). 토큰이 지금 멈춤의 것이 아니면 아무것도 하지 않는다. */
    public void complete(long token, Runnable body) {
        checkThread();
        if (finished || !suspended || token != generation) return;
        suspended = false;
        driver.accept(body);
    }

    public boolean isSuspended() { return suspended; }

    public boolean isRunning() { return running; }

    public boolean isFinished() { return finished; }

    public long generation() { return generation; }

    /** 컨텍스트 종료 future(정상 종료·한도 중단·폐기 모두 완료). */
    public CompletableFuture<Void> onFinished() { return done; }

    public void setDriver(Consumer<Runnable> driver) { this.driver = driver; }

    private void finish() {
        if (finished) return;
        finished = true;
        if (tracer != null) {   // 바닐라 ExecutionContext.close: 컨텍스트가 끝나면 추적 파일을 닫는다
            try {
                tracer.close();
            } catch (RuntimeException e) {
                log.warn(Lang.t("cmd.tracer-close-failed"), e);
            }
        }
        done.complete(null);
    }

    /** 남은 항목을 버리고 끝낸다(실행 중 예외·서버 종료). 이후의 완료 홉은 무시된다. */
    public void abort() {
        newTopCommands.clear();
        commandQueue.clear();
        functionRun = null;
        pendingDefer = null;
        pendingDeferTimeout = null;
        suspended = false;
        finish();
    }
}
