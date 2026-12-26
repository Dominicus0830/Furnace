// 실행 큐(Furnace 의 멈춤·재개를 가진 덱): 새 항목은 그 항목 직후에 넣은 순서대로 돈다, 전역 스레드 전용.
// 1.20.1 의 함수 한도·호출 순서·/return 은 FunctionTest 가 본다.
package org.domi.furnace.server.command.exec;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.domi.furnace.server.sched.GlobalThread;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExecutionContextTest {

    private GlobalThread global;

    @BeforeEach
    void setUp() { global = new GlobalThread("exec-test-global"); }

    @AfterEach
    void tearDown() { global.close(); }

    private ExecutionContext context() {
        return new ExecutionContext(() -> 1000, global, r -> global.execute(r), Duration.ofSeconds(5));
    }

    private void onGlobal(Runnable r) { global.execute(r).join(); }

    private static EntryAction record(List<String> log, String name, Consumer<ExecutionContext> then) {
        return (ctx, frame) -> {
            log.add(name);
            if (then != null) then.accept(ctx);
        };
    }

    @Test
    void entriesQueuedByAnEntryRunRightAfterItInOrder() {
        List<String> log = new ArrayList<>();
        onGlobal(() -> {
            ExecutionContext ctx = context();
            ExecutionContext.queueInitialAction(ctx, (c, frame) -> {
                log.add("A");
                c.queueNext(new CommandQueueEntry(frame, record(log, "a1", cc -> cc.queueNext(new CommandQueueEntry(frame, record(log, "a1x", null))))));
                c.queueNext(new CommandQueueEntry(frame, record(log, "a2", null)));
                c.queueNext(new CommandQueueEntry(frame, record(log, "a3", null)));
            });
            ExecutionContext.queueInitialAction(ctx, record(log, "B", null));
            ctx.run();
            assertTrue(ctx.isFinished());
        });
        assertEquals(List.of("A", "a1", "a1x", "a2", "a3", "B"), log);
    }

    @Test
    void publicMethodsAssertGlobalThread() {
        ExecutionContext ctx = context();
        assertThrows(AssertionError.class, () -> ExecutionContext.queueInitialAction(ctx, (c, f) -> {}));
        assertThrows(AssertionError.class, ctx::run);
    }
}
