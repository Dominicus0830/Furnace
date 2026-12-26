// 바닐라 1.20.1 ServerFunctionManager.ExecutionContext — 함수 하나(와 그 안에서 부른 함수)의 실행 상태.
// 함수 줄은 큐 항목 하나씩이다. 줄 안에서 부른 함수는 모아 두었다가 그 줄(모든 포크)이 끝난 뒤 큐 앞에 넣는다(부른 순서대로, 깊이 우선).
// /return 이 불리면 그 줄이 끝난 뒤 같은 깊이 이상의 남은 항목과 모아 둔 호출을 버린다. 한도(maxCommandChainLength)는 항목(줄·호출) 수다.
package org.domi.furnace.server.command.exec;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import org.domi.furnace.api.event.server.FunctionExecuteEvent;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.function.CommandFunction;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.ServerFunctionManager")
public final class FunctionRun {

    /** 함수 하나가 끝났을 때: 실행한 항목 수와, /return 이 있었으면 마지막 값. */
    @FunctionalInterface
    public interface Done {
        void accept(ExecutionContext context, int executed, OptionalInt returned);
    }

    final int limit;
    int executed;
    /** 큐에서 기다리는 줄·호출 수(바닐라 commandQueue.size()). */
    int pending;
    boolean aborted;
    private OptionalInt returned = OptionalInt.empty();
    final List<Call> nested = new ArrayList<>();
    /** 지금 도는 줄의 결과(brigadier execute 의 반환값: 포크면 성공한 횟수, 아니면 결과의 합)와 오류 여부. */
    private int lineSum;
    private int lineSuccesses;
    private boolean lineForked;
    private boolean lineFailed;

    FunctionRun(int limit) { this.limit = limit; }

    /**
     * /return: 지금 줄이 끝나면 그 깊이를 끊는다. 값은 바깥 함수(깊이 0) 줄의 것만 남는다 — 함수 안에서 부른 함수의 /return 은
     * 바닐라에서 그 /function 의 버려진 결과 받개로 간다.
     */
    void returnValue(int value, int depth) {
        if (depth == 0) returned = OptionalInt.of(value);
        aborted = true;
    }

    OptionalInt returned() { return returned; }

    void recordResult(boolean forked, boolean success, int result) {
        lineForked |= forked;
        if (success) {
            lineSuccesses++;
            lineSum += result;
        } else if (!forked) {
            lineFailed = true;
        }
    }

    private void startLine() {
        lineSum = 0;
        lineSuccesses = 0;
        lineForked = false;
        lineFailed = false;
    }

    /** 함수 줄 하나. */
    static final class Line implements EntryAction {
        private final FunctionRun run;
        private final UnboundEntryAction action;
        private final CommandSource source;

        Line(FunctionRun run, UnboundEntryAction action, CommandSource source) {
            this.run = run;
            this.action = action;
            this.source = source;
        }

        @Override
        public void execute(ExecutionContext context, Frame frame) {
            run.pending--;
            run.startLine();
            // 줄의 끝은 덱에 먼저 놓는다: 줄이 넣는 항목(재개 뒤 것 포함)은 모두 그 앞에 놓인다
            context.first(new CommandQueueEntry(frame, new LineEnd(run, action)));
            action.execute(source, context, frame);
        }
    }

    /** 줄 끝: 추적 결과를 알리고, /return 이면 버리고 아니면 모아 둔 호출을 앞에 넣는다. */
    private static final class LineEnd implements EntryAction {
        private final FunctionRun run;
        private final UnboundEntryAction action;

        LineEnd(FunctionRun run, UnboundEntryAction action) {
            this.run = run;
            this.action = action;
        }

        @Override
        public void execute(ExecutionContext context, Frame frame) {
            TraceCallbacks tracer = context.tracer();
            if (tracer != null && !run.lineFailed && action instanceof BuildContexts line) {
                tracer.onReturn(frame.depth(), line.commandLine(), run.lineForked ? run.lineSuccesses : run.lineSum);
            }
            if (run.aborted) {
                run.aborted = false;
                context.discardAtDepthOrHigher(run, frame.depth());
            } else {
                for (int i = run.nested.size() - 1; i >= 0; i--) {
                    Call call = run.nested.get(i);
                    context.first(new CommandQueueEntry(new Frame(call.depth), call));
                    run.pending++;
                }
            }
            run.nested.clear();
            count(context, run);
        }
    }

    static void count(ExecutionContext context, FunctionRun run) {
        if (++run.executed >= run.limit) context.discardRun(run);
    }

    /** 줄 안에서 부른 함수(바닐라 FunctionEntry): 줄들을 한 깊이 아래로 큐 앞에 넣는다. */
    static final class Call implements EntryAction {
        private final CommandFunction function;
        private final CommandSource source;
        final int depth;

        Call(CommandFunction function, CommandSource source, int depth) {
            this.function = function;
            this.source = source;
            this.depth = depth;
        }

        @Override
        public void execute(ExecutionContext context, Frame frame) {
            FunctionRun run = context.functionRun();
            run.pending--;
            if (CallFunction.allowed(function, source, FunctionExecuteEvent.Trigger.NESTED, frame.depth() + 1)) {
                TraceCallbacks tracer = context.tracer();
                if (tracer != null) tracer.onCall(frame.depth(), function.id(), function.entries().size());
                context.pushLines(run, function, source, frame.depth() + 1, run.limit - run.pending);
            }
            count(context, run);
        }
    }

    /** 함수 끝: 바깥 상태를 되돌리고 결과를 알린다. 깊이 -1 이라 /return 이 버리지 않는다. */
    static final class End implements EntryAction {
        final FunctionRun run;
        private final FunctionRun outer;
        private final Done done;

        End(FunctionRun run, FunctionRun outer, Done done) {
            this.run = run;
            this.outer = outer;
            this.done = done;
        }

        @Override
        public void execute(ExecutionContext context, Frame frame) {
            context.restore(outer);
            done.accept(context, run.executed, run.returned());
        }
    }
}
