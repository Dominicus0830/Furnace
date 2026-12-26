// 바닐라 MinMaxBounds(Doubles·Ints) — "1", "1..", "..5", "1..5" 형식 범위.
package org.domi.furnace.server.command.arguments;

import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;

@VanillaPort({"net.minecraft.advancements.critereon.MinMaxBounds", "net.minecraft.advancements.critereon.WrappedMinMaxBounds"})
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

    private static final double OPEN_MAX = wrapDegrees(359.0F);

    /**
     * 바닐라 EntitySelectorParser.createRotationPredicate: 값을 -180..180 으로 접고, 아래 끝이 위 끝보다 크면 경계를 넘는 범위로 본다.
     * 열린 끝은 무한이 아니라 아래는 0도, 위는 359도(-1도)다 — "30.." 은 -170도에도 맞고 "..30" 은 -10도에 맞지 않는다.
     */
    public boolean matchesDegrees(double value) {
        double lo = min == null ? 0.0 : min, hi = max == null ? OPEN_MAX : max, d = value % 360.0;
        if (d >= 180.0) d -= 360.0;
        if (d < -180.0) d += 360.0;
        return lo > hi ? d >= lo || d <= hi : d >= lo && d <= hi;
    }

    /** Mth.wrapDegrees(float). */
    private static float wrapDegrees(float v) {
        float f = v % 360.0F;
        if (f >= 180.0F) f -= 360.0F;
        if (f < -180.0F) f += 360.0F;
        return f;
    }

    /**
     * 바닐라 WrappedMinMaxBounds.fromReader(소수 허용, Mth::wrapDegrees): 끝값을 float 각도로 접고 뒤바뀐 범위(170..-170)를 허용한다.
     * 수를 못 읽은 오류는 읽던 자리를 그대로 가리킨다(빈 범위만 시작 자리로 되돌린다).
     */
    public static MinMaxBounds fromReaderDegrees(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        Double min = readDegrees(reader), max = min;
        if (reader.canRead(2) && reader.peek() == '.' && reader.peek(1) == '.') {
            reader.skip();
            reader.skip();
            max = readDegrees(reader);
        }
        if (min == null && max == null) {
            reader.setCursor(start);
            throw ERROR_EMPTY.createWithContext(reader);
        }
        return new MinMaxBounds(min, max);
    }

    private static Double readDegrees(StringReader reader) throws CommandSyntaxException {
        int start = reader.getCursor();
        while (reader.canRead() && isAllowedInputChar(reader)) reader.skip();
        String s = reader.getString().substring(start, reader.getCursor());
        if (s.isEmpty()) return null;
        try {
            return (double) wrapDegrees(Float.parseFloat(s));
        } catch (NumberFormatException e) {
            throw CommandSyntaxException.BUILT_IN_EXCEPTIONS.readerInvalidDouble().createWithContext(reader, s);
        }
    }

    public static MinMaxBounds fromReader(StringReader reader, boolean intsOnly) throws CommandSyntaxException {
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
            if (min != null && max != null && min > max) throw ERROR_SWAPPED.createWithContext(reader);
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
