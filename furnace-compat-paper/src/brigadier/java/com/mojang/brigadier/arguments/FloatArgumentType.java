package com.mojang.brigadier.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class FloatArgumentType implements ArgumentType<Float> {
    private static final Collection<String> EXAMPLES = List.of("0", "1.2", ".5", "-1", "-.5", "-1234.56");

    private final float minimum;
    private final float maximum;

    private FloatArgumentType(float minimum, float maximum) {
        this.minimum = minimum;
        this.maximum = maximum;
    }

    public static FloatArgumentType floatArg() { return floatArg(-Float.MAX_VALUE); }

    public static FloatArgumentType floatArg(float min) { return floatArg(min, Float.MAX_VALUE); }

    public static FloatArgumentType floatArg(float min, float max) { return new FloatArgumentType(min, max); }

    public static float getFloat(CommandContext<?> context, String name) { return context.getArgument(name, Float.class); }

    public float getMinimum() { return minimum; }

    public float getMaximum() { return maximum; }

    @Override
    public Float parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        float result = reader.readFloat();
        if (result < minimum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.floatTooLow().createWithContext(reader, result, minimum);
        }
        if (result > maximum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.floatTooHigh().createWithContext(reader, result, maximum);
        }
        return result;
    }

    @Override
    public boolean equals(Object o) { return o instanceof FloatArgumentType t && t.minimum == minimum && t.maximum == maximum; }

    @Override
    public int hashCode() { return java.util.Objects.hash(minimum, maximum); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }
}
