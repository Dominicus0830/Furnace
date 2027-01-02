// 바닐라 HexColorArgument(minecraft:hex_color): 3자리("F00")나 6자리("FF0000") 16진 색. 값은 RGB 정수.
package org.domi.furnace.server.command.arguments;

import java.util.Collection;
import java.util.List;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.command.brigadier.ArgumentType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;

public final class HexColorArgument implements ArgumentType<Integer> {

    private static final List<String> EXAMPLES = List.of("F00", "FF0000");
    public static final DynamicCommandExceptionType ERROR_INVALID_HEX =
            new DynamicCommandExceptionType(code -> Text.translatable("argument.hexcolor.invalid", code));

    public static HexColorArgument hexColor() { return new HexColorArgument(); }

    @Override
    public Integer parse(StringReader reader) throws CommandSyntaxException {
        String s = reader.readUnquotedString();
        if (s.length() != 3 && s.length() != 6) throw ERROR_INVALID_HEX.createWithContext(reader, s);
        for (int i = 0; i < s.length(); i++) {
            if (Character.digit(s.charAt(i), 16) < 0) throw ERROR_INVALID_HEX.createWithContext(reader, s);
        }
        int rgb = Integer.parseInt(s, 16);
        if (s.length() == 6) return rgb;
        return ((rgb >> 8 & 0xF) * 0x11) << 16 | ((rgb >> 4 & 0xF) * 0x11) << 8 | (rgb & 0xF) * 0x11;
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }

    @Override
    public String networkId() { return "minecraft:hex_color"; }
}
