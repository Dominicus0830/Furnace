// 함수 호출 진입점(바닐라 1.20.1 ServerFunctionManager.execute): 함수 밖에서 부르면 새 실행을 시작해 줄들을 큐 앞에 놓고,
// 함수 안에서 부르면 지금 줄이 끝난 뒤로 미루고 결과 0 을 바로 낸다.
package org.domi.furnace.server.command.exec;

import java.util.OptionalInt;
import org.domi.furnace.api.event.server.FunctionExecuteEvent;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.function.CommandFunction;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.ServerFunctionManager")
public final class CallFunction implements EntryAction {

    private final CommandFunction function;
    private final CommandSource source;
    private final FunctionRun.Done done;
    /** 플러그인 FunctionExecuteEvent 용: tick·load·schedule 이 부른 호출이면 그 종류, 아니면 null(COMMAND). */
    private final FunctionExecuteEvent.Trigger trigger;

    public CallFunction(CommandFunction function, CommandSource source, FunctionExecuteEvent.Trigger trigger, FunctionRun.Done done) {
        this.function = function;
        this.source = source;
        this.trigger = trigger;
        this.done = done;
    }

    @Override
    public void execute(ExecutionContext context, Frame frame) {
        if (context.functionRun() != null) {
            context.delayCall(function, source);
            done.accept(context, 0, OptionalInt.empty());
            return;
        }
        if (!allowed(function, source, trigger != null ? trigger : FunctionExecuteEvent.Trigger.COMMAND, 0)) {
            done.accept(context, 0, OptionalInt.empty());   // 플러그인이 취소: 본문은 돌리지 않는다
            return;
        }
        context.startFunction(function, source, done);
    }

    static boolean allowed(CommandFunction function, CommandSource source, FunctionExecuteEvent.Trigger trigger, int depth) {
        if (source.getServer() == null) return true;
        var events = source.getServer().gameEvents();
        return !events.wantsFunctionExecute() || events.functionExecute(source, function.id().toString(), trigger, depth);
    }
}
