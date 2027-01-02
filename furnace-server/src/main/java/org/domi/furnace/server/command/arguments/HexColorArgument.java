// /waypoint modify ... color hex 의 색 인자: 3자리(F00) 또는 6자리(FF0000) 16진수, 결과는 불투명 ARGB.
package org.domi.furnace.server.command.arguments;

import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.SharedSuggestions;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.CommandContext;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.Suggestions;
import org.domi.furnace.server.command.brigadier.SuggestionsBuilder;

@VanillaPort("net.minecraft.commands.arguments.HexColorArgument")
public final class HexColorArgument implements ArgumentType<Integer> {

    private static final DynamicCommandExceptionType ERROR_INVALID_HEX = new DynamicCommandExceptionType(o -> Text.translatable("argument.hexcolor.invalid", o));
    private static final Collection<String> EXAMPLES = Arrays.asList("F00", "FF0000");

    public static HexColorArgument hexColor() { return new HexColorArgument(); }

    @Override
    public Integer parse(StringReader r) throws CommandSyntaxException {
        String s = r.readUnquotedString();
        int rgb = switch (s.length()) {
            case 3 -> Integer.parseInt("" + s.charAt(0) + s.charAt(0), 16) << 16
                    | Integer.parseInt("" + s.charAt(1) + s.charAt(1), 16) << 8
                    | Integer.parseInt("" + s.charAt(2) + s.charAt(2), 16);
            case 6 -> Integer.parseInt(s.substring(0, 2), 16) << 16
                    | Integer.parseInt(s.substring(2, 4), 16) << 8
                    | Integer.parseInt(s.substring(4, 6), 16);
            default -> throw ERROR_INVALID_HEX.createWithContext(r, s);
        };
        return 0xFF000000 | rgb;
    }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> c, SuggestionsBuilder b) {
        return SharedSuggestions.suggest(EXAMPLES, b);
    }

    @Override public Collection<String> getExamples() { return EXAMPLES; }

    @Override public String networkId() { return "minecraft:hex_color"; }
}
