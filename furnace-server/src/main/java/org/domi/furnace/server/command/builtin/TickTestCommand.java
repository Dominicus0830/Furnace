// 시험 전용 `tick freeze|unfreeze|step <n>` — 1.20.1 에는 /tick 이 없어 -Dfurnace.tickCommand=true 일 때만 등록한다.
// 장면 대조(tools/scene-diff)가 바닐라 쪽(Carpet /tick)과 틱 단위로 견주는 데 쓴다. 기본 명령 나무는 바닐라 1.20.1 그대로다.
package org.domi.furnace.server.command.builtin;

import static org.domi.furnace.server.command.Commands.argument;
import static org.domi.furnace.server.command.Commands.literal;

import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.Arguments;
import org.domi.furnace.server.command.brigadier.CommandDispatcher;

public final class TickTestCommand {

    /** 이 시스템 프로퍼티가 true 면 등록한다. */
    public static final String PROPERTY = "furnace.tickCommand";

    private TickTestCommand() {}

    public static void register(CommandDispatcher<CommandSource> d) {
        d.register(literal("tick").requires(s -> s.hasPermission(3))
                .then(literal("freeze").executes(c -> frozen(c.getSource(), true)))
                .then(literal("unfreeze").executes(c -> frozen(c.getSource(), false)))
                .then(literal("step").then(argument("ticks", Arguments.integer(1)).executes(c -> {
                    int ticks = c.getArgument("ticks", Integer.class);
                    if (!c.getSource().getServer().stepTicks(ticks)) {
                        c.getSource().sendFailure(Text.text("The game must be frozen first"));
                        return 0;
                    }
                    c.getSource().sendSuccess(() -> Text.text("Stepping " + ticks + " tick(s)"), true);
                    return 1;
                }))));
    }

    private static int frozen(CommandSource source, boolean frozen) {
        source.getServer().setTickFrozen(frozen);
        source.sendSuccess(() -> Text.text(frozen ? "The game is frozen" : "The game is running normally"), true);
        return 1;
    }
}
