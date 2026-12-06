package com.mojang.brigadier.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class IntegerArgumentType implements ArgumentType<Integer> {
    private static final Collection<String> EXAMPLES = List.of("0", "123", "-123");

    private final int minimum;
    private final int maximum;

    private IntegerArgumentType(int minimum, int maximum) {
        this.minimum = minimum;
        this.maximum = maximum;
    }

    public static IntegerArgumentType integer() { return integer(Integer.MIN_VALUE); }

    public static IntegerArgumentType integer(int min) { return integer(min, Integer.MAX_VALUE); }

    public static IntegerArgumentType integer(int min, int max) { return new IntegerArgumentType(min, max); }

    public static int getInteger(CommandContext<?> context, String name) { return context.getArgument(name, Integer.class); }

    public int getMinimum() { return minimum; }

    public int getMaximum() { return maximum; }

    @Override
    public Integer parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        int result = reader.readInt();
        if (result < minimum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.integerTooLow().createWithContext(reader, result, minimum);
        }
        if (result > maximum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.integerTooHigh().createWithContext(reader, result, maximum);
        }
        return result;
    }

    @Override
    public boolean equals(Object o) { return o instanceof IntegerArgumentType t && t.minimum == minimum && t.maximum == maximum; }

    @Override
    public int hashCode() { return java.util.Objects.hash(minimum, maximum); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }
}
