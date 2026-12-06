package com.mojang.brigadier.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import java.util.List;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class DoubleArgumentType implements ArgumentType<Double> {
    private static final Collection<String> EXAMPLES = List.of("0", "1.2", ".5", "-1", "-.5", "-1234.56");

    private final double minimum;
    private final double maximum;

    private DoubleArgumentType(double minimum, double maximum) {
        this.minimum = minimum;
        this.maximum = maximum;
    }

    public static DoubleArgumentType doubleArg() { return doubleArg(-Double.MAX_VALUE); }

    public static DoubleArgumentType doubleArg(double min) { return doubleArg(min, Double.MAX_VALUE); }

    public static DoubleArgumentType doubleArg(double min, double max) { return new DoubleArgumentType(min, max); }

    public static double getDouble(CommandContext<?> context, String name) { return context.getArgument(name, Double.class); }

    public double getMinimum() { return minimum; }

    public double getMaximum() { return maximum; }

    @Override
    public Double parse(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        double result = reader.readDouble();
        if (result < minimum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.doubleTooLow().createWithContext(reader, result, minimum);
        }
        if (result > maximum) {
            reader.setCursor(start);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.doubleTooHigh().createWithContext(reader, result, maximum);
        }
        return result;
    }

    @Override
    public boolean equals(Object o) { return o instanceof DoubleArgumentType t && t.minimum == minimum && t.maximum == maximum; }

    @Override
    public int hashCode() { return java.util.Objects.hash(minimum, maximum); }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }
}
