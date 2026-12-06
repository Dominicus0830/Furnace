package com.mojang.brigadier.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class LongArgumentType implements ArgumentType<Long> {
    private static final Collection<String> EXAMPLES = List.of("0", "123", "-123");

    private final long minimum;
    private final long maximum;

    private LongArgumentType(long minimum, long maximum) {
        this.minimum = minimum;
        this.maximum = maximum;
    }

    public static LongArgumentType longArg() { return longArg(Long.MIN_VALUE); }

    public static LongArgumentType longArg(long min) { return longArg(min, Long.MAX_VALUE); }

    public static LongArgumentType longArg(long min, long max) { return new LongArgumentType(min, max); }

    public static long getLong(CommandContext<?> context, String name) { return context.getArgument(name, Long.class); }

    public long getMinimum() { return minimum; }

    public long getMaximum() { return maximum; }

    @Override
    public Long parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        long result = reader.readLong();
        if (result < minimum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.longTooLow().createWithContext(reader, result, minimum);
        }
        if (result > maximum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.longTooHigh().createWithContext(reader, result, maximum);
        }
        return result;
    }

    @Override
    public boolean equals(Object o) { return o instanceof LongArgumentType t && t.minimum == minimum && t.maximum == maximum; }

    @Override
    public int hashCode() { return java.util.Objects.hash(minimum, maximum); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }
}
