// 바닐라 1.20.1 FunctionCommand · ReturnCommand. 함수 실행 규칙은 command.exec.FunctionRun.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import java.util.Collection;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.arguments.FunctionArgument;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.ContextChain;
import org.domi.furnace.server.command.brigadier.SuggestionProvider;
import org.domi.furnace.server.command.exec.CallFunction;
import org.domi.furnace.server.command.exec.CallbackAwait;
import org.domi.furnace.server.command.exec.ChainModifiers;
import org.domi.furnace.server.command.exec.CustomCommandExecutor;
import org.domi.furnace.server.command.exec.ExecutionContext;
import org.domi.furnace.server.command.exec.ExecutionControl;
import org.domi.furnace.server.function.CommandFunction;
import org.domi.furnace.server.function.FunctionLibrary;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.server.commands.FunctionCommand", "net.minecraft.server.commands.ReturnCommand"})
public final class FunctionCommands {

    private FunctionCommands() {}

    /** 태그(# 접두) 다음 함수 id. */
    public static final SuggestionProvider<CommandSource> SUGGEST_FUNCTION = (c, b) -> {
        FunctionLibrary lib = c.getSource().getServer().functions().library();
        SharedSuggestions.suggestResource(lib.tagIds(), b, "#");
        return SharedSuggestions.suggestResource(lib.functions().keySet(), b);
    };

    public static void registerFunction(CommandDispatcher<CommandSource> d) {
        d.register(literal("function").requires(s -> s.hasPermission(2))
                .then(argument("name", FunctionArgument.functions()).suggests(SUGGEST_FUNCTION).executes(new FunctionExecutor())));
    }

    /** 바닐라 runFunction: 함수마다 실행하고, 반환값(/return)이 있으면 그것을, 없으면 실행한 항목 수를 더해 알린다. */
    static final class FunctionExecutor extends CustomCommandExecutor.WithErrorHandling implements CustomCommandExecutor.CommandAdapter {
        @Override
        protected void runGuarded(CommandSource source, ContextChain<CommandSource> chain, ChainModifiers modifiers, ExecutionControl control)
                throws CommandSyntaxException {
            CommandContext<CommandSource> ctx = chain.getTopContext().copyFor(source);
            Collection<CommandFunction> functions = FunctionArgument.getFunctions(ctx, "name");
            // 바닐라 withSuppressedOutput().withMaximumPermission(2) — 콜백(execute store)은 함수 안 명령에도 그대로 붙는다
            CommandSource callSource = source.withSilent().withMaximumPermission(2);
            final class Sum {
                int value;
                boolean returned;
            }
            Sum sum = new Sum();
            for (CommandFunction function : functions) {
                control.queueNext(new CallFunction(function, callSource, null, (context, executed, returned) -> {
                    sum.value += returned.orElse(executed);
                    sum.returned |= returned.isPresent();
                }));
            }
            boolean forked = modifiers.isForked();
            control.queueNext((context, frame) -> {
                int total = sum.value;
                if (functions.size() == 1) {
                    Text id = Text.text(functions.iterator().next().id().toString());
                    String key = sum.returned ? "commands.function.success.single.result" : "commands.function.success.single";
                    source.sendSuccess(() -> Text.translatable(key, total, id), true);
                } else if (sum.returned) {
                    source.sendSuccess(() -> Text.translatable("commands.function.success.multiple.result", functions.size()), true);
                } else {
                    source.sendSuccess(() -> Text.translatable("commands.function.success.multiple", total, functions.size()), true);
                }
                context.recordResult(forked, true, total);
                CallbackAwait.then(context, source.callback().onSuccess(total), () -> {});
            });
        }
    }

    // ---------------------------------------------------------------- /return

    public static void registerReturn(CommandDispatcher<CommandSource> d) {
        d.register(literal("return").requires(s -> s.hasPermission(2))
                .then(argument("value", Arguments.integer()).executes(c -> {
                    int value = c.getArgument("value", Integer.class);
                    ExecutionContext context = c.getSource().executionContext();
                    if (context != null) context.returnFromFunction(value);
                    return value;
                })));
    }
}
