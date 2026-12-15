// 바닐라 RangeArgument.Floats(minecraft:float_range) — "5.2", "1..", "..5", "0.5..5" 실수 범위. 속성 없음.
package org.domi.furnace.server.command.arguments;

import java.util.Collection;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.CommandSource;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.StringReader;

@VanillaPort("net.minecraft.commands.arguments.RangeArgument$Floats")
public final class FloatRangeArgument implements ArgumentType<MinMaxBounds> {

    private static final List<String> EXAMPLES = List.of("0..5.2", "0", "-5.4", "-100.76..", "..100");

    public static FloatRangeArgument floatRange() { return new FloatRangeArgument(); }

    public static MinMaxBounds getRange(CommandContext<CommandSource> ctx, String name) { return ctx.getArgument(name, MinMaxBounds.class); }

    @Override
    public MinMaxBounds parse(StringReader reader) throws CommandSyntaxException { return MinMaxBounds.fromReader(reader, false); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:float_range"; }
}
