// 바닐라 MinMaxBounds(Doubles·Ints) — "1", "1..", "..5", "1..5" 형식 범위.
package org.domi.furnace.server.command.arguments;

import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.advancements.critereon.MinMaxBounds")
public record MinMaxBounds(Double min, Double max) {

    public static final SimpleCommandExceptionType ERROR_EMPTY = new SimpleCommandExceptionType(Text.translatable("argument.range.empty"));
    public static final SimpleCommandExceptionType ERROR_SWAPPED = new SimpleCommandExceptionType(Text.translatable("argument.range.swapped"));
    public static final SimpleCommandExceptionType ERROR_INTS_ONLY = new SimpleCommandExceptionType(Text.translatable("argument.range.ints"));
    public static final MinMaxBounds ANY = new MinMaxBounds(null, null);

    public boolean isAny() { return min == null && max == null; }

    public boolean matches(double v) { return (min == null || min <= v) && (max == null || v <= max); }

    public boolean matchesSqr(double sq) {
        return (min == null || min * min <= sq) && (max == null || sq <= max * max);
    }

    /**
     * 바닐라 EntitySelectorParser.createRotationPredicate — 값을 -180..180 으로 접고, 빈 끝은 0 과 359(접으면 -1),
     * min>max 면 경계를 넘는 범위(f>=min 또는 f<=max).
     */
    public boolean matchesDegrees(double value) {
        double f = wrapDegrees(value), lo = min == null ? 0.0 : min, hi = max == null ? -1.0 : max;
        return lo > hi ? f >= lo || f <= hi : f >= lo && f <= hi;
    }

    private static double wrapDegrees(double v) {
        double d = v % 360.0;
        if (d >= 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return d;
    }

    /** 바닐라 WrappedMinMaxBounds.fromReader(Mth::wrapDegrees) — 소수 허용, 끝값을 각도로 접고, 뒤바뀐 범위(170..-170)를 허용한다. */
    public static MinMaxBounds fromReaderDegrees(StringReader reader) throws CommandSyntaxException {
        MinMaxBounds b = fromReader(reader, false, true);
        return new MinMaxBounds(b.min == null ? null : wrapDegrees(b.min), b.max == null ? null : wrapDegrees(b.max));
    }

    public static MinMaxBounds fromReader(StringReader reader, boolean intsOnly) throws CommandSyntaxException {
        return fromReader(reader, intsOnly, false);
    }

    private static MinMaxBounds fromReader(StringReader reader, boolean intsOnly, boolean allowSwapped) throws CommandSyntaxException {
        if (!reader.canRead()) throw ERROR_EMPTY.createWithContext(reader);
        int start = reader.getCursor();
        try {
            Double min = readNumber(reader, intsOnly);
            Double max;
            if (reader.canRead(2) && reader.peek() == '.' && reader.peek(1) == '.') {
                reader.skip();
                reader.skip();
                max = readNumber(reader, intsOnly);
                if (min == null && max == null) throw ERROR_EMPTY.createWithContext(reader);
            } else {
                max = min;
            }
            if (min == null && max == null) throw ERROR_EMPTY.createWithContext(reader);
            if (!allowSwapped && min != null && max != null && min > max) throw ERROR_SWAPPED.createWithContext(reader);
            return new MinMaxBounds(min, max);
        } catch (CommandSyntaxException e) {
            reader.setCursor(start);
            throw new CommandSyntaxException(e.getType(), e.getRawMessage(), e.getInput(), start);
        }
    }

    private static Double readNumber(StringReader reader, boolean intsOnly) throws CommandSyntaxException {
        int start = reader.getCursor();
        while (reader.canRead() && isAllowedInputChar(reader)) reader.skip();
        String s = reader.getString().substring(start, reader.getCursor());
        if (s.isEmpty()) return null;
        try {
            if (intsOnly) return (double) Integer.parseInt(s);
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            if (intsOnly) throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.readerInvalidInt().createWithContext(reader, s);
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.readerInvalidDouble().createWithContext(reader, s);
        }
    }

    private static boolean isAllowedInputChar(StringReader reader) {
        char c = reader.peek();
        if (c >= '0' && c <= '9' || c == '-') return true;
        if (c != '.') return false;
        return !reader.canRead(2) || reader.peek(1) != '.';
    }
}
