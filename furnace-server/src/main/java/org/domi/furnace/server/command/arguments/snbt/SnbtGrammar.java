// 바닐라 SnbtGrammar·SnbtOperations(1.21.8). 결과는 서버의 NBT 값(Byte…NbtCompound)으로 바로 만든다(NbtOps 하나만 쓴다).
package org.domi.furnace.server.command.arguments.snbt;

import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.command.arguments.snbt.Packrat.Atom;
import org.domi.furnace.server.command.arguments.snbt.Packrat.Delayed;
import org.domi.furnace.server.command.arguments.snbt.Packrat.Dictionary;
import org.domi.furnace.server.command.arguments.snbt.Packrat.Entry;
import org.domi.furnace.server.command.arguments.snbt.Packrat.Scope;
import org.domi.furnace.server.command.arguments.snbt.Packrat.State;
import org.domi.furnace.server.command.arguments.snbt.Packrat.Term;
import org.domi.furnace.server.command.brigadier.CommandSyntaxException;
import org.domi.furnace.server.command.brigadier.DynamicCommandExceptionType;
import org.domi.furnace.server.command.brigadier.SimpleCommandExceptionType;
import org.domi.furnace.server.command.brigadier.StringReader;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtList;

@VanillaPort({"net.minecraft.nbt.SnbtGrammar", "net.minecraft.nbt.SnbtOperations"})
public final class SnbtGrammar {
    private SnbtGrammar() {}

    private static DynamicCommandExceptionType dynamic(String key) {
        return new DynamicCommandExceptionType(a -> Text.translatable(key, String.valueOf(a)));
    }

    private static Delayed simple(String name) {
        return Delayed.of(new SimpleCommandExceptionType(Text.translatable("snbt.parser." + name)));
    }

    private static final DynamicCommandExceptionType NUMBER_PARSE_FAILURE = dynamic("snbt.parser.number_parse_failure");
    private static final DynamicCommandExceptionType EXPECTED_HEX_ESCAPE = dynamic("snbt.parser.expected_hex_escape");
    private static final DynamicCommandExceptionType INVALID_CODEPOINT = dynamic("snbt.parser.invalid_codepoint");
    private static final DynamicCommandExceptionType NO_SUCH_OPERATION = dynamic("snbt.parser.no_such_operation");
    private static final Delayed EXPECTED_INTEGER_TYPE = simple("expected_integer_type");
    private static final Delayed EXPECTED_FLOAT_TYPE = simple("expected_float_type");
    private static final Delayed EXPECTED_NON_NEGATIVE = simple("expected_non_negative_number");
    private static final Delayed INVALID_CHARACTER_NAME = simple("invalid_character_name");
    private static final Delayed INVALID_ARRAY_ELEMENT_TYPE = simple("invalid_array_element_type");
    private static final Delayed INVALID_UNQUOTED_START = simple("invalid_unquoted_start");
    private static final Delayed EXPECTED_UNQUOTED_STRING = simple("expected_unquoted_string");
    private static final Delayed INVALID_STRING_CONTENTS = simple("invalid_string_contents");
    private static final Delayed EXPECTED_BINARY = simple("expected_binary_numeral");
    private static final Delayed UNDERSCORE_NOT_ALLOWED = simple("undescore_not_allowed");   // 바닐라 번역 키의 오타 그대로
    private static final Delayed EXPECTED_DECIMAL = simple("expected_decimal_numeral");
    private static final Delayed EXPECTED_HEX = simple("expected_hex_numeral");
    private static final Delayed EMPTY_KEY = simple("empty_key");
    private static final Delayed LEADING_ZERO = simple("leading_zero_not_allowed");
    private static final Delayed INFINITY = simple("infinity_not_allowed");
    private static final Delayed EXPECTED_STRING_UUID = simple("expected_string_uuid");
    private static final Delayed EXPECTED_NUMBER_OR_BOOLEAN = simple("expected_number_or_boolean");

    private static final Pattern UNICODE_NAME = Pattern.compile("[-a-zA-Z0-9 ]+");

    private enum Sign {
        PLUS, MINUS;

        void append(StringBuilder b) { if (this == MINUS) b.append('-'); }
    }

    private enum TypeSuffix { FLOAT, DOUBLE, BYTE, SHORT, INT, LONG }

    private enum Base { BINARY, DECIMAL, HEX }

    private record IntegerSuffix(Boolean signed, TypeSuffix type) {}

    private record Signed(Sign sign, String value) {}

    private record IntegerLiteral(Sign sign, Base base, String digits, IntegerSuffix suffix) {
        Object create(State state) { return create(suffix.type != null ? suffix.type : TypeSuffix.INT, state); }

        Object create(TypeSuffix type, State state) {
            boolean signed = suffix.signed != null ? suffix.signed : base == Base.DECIMAL;
            if (!signed && sign == Sign.MINUS) {
                state.error(EXPECTED_NON_NEGATIVE);
                return null;
            }
            String s = digits;
            boolean underscores = digits.indexOf('_') != -1;
            if (sign == Sign.MINUS || underscores) {
                StringBuilder b = new StringBuilder();
                sign.append(b);
                clean(b, digits);
                s = b.toString();
            }
            int radix = switch (base) {
                case BINARY -> 2;
                case DECIMAL -> 10;
                case HEX -> 16;
            };
            try {
                switch (type) {
                    case BYTE -> {
                        if (signed) return Byte.parseByte(s, radix);
                        int v = Integer.parseInt(s, radix);
                        if (v >> 8 != 0) throw new NumberFormatException("out of range: " + v);
                        return (byte) v;
                    }
                    case SHORT -> {
                        if (signed) return Short.parseShort(s, radix);
                        int v = Integer.parseInt(s, radix);
                        if (v >> 16 != 0) throw new NumberFormatException("out of range: " + v);
                        return (short) v;
                    }
                    case INT -> {
                        if (signed) return Integer.parseInt(s, radix);
                        return Integer.parseUnsignedInt(s, radix);
                    }
                    case LONG -> {
                        if (signed) return Long.parseLong(s, radix);
                        return Long.parseUnsignedLong(s, radix);
                    }
                    default -> {
                        state.error(EXPECTED_INTEGER_TYPE);
                        return null;
                    }
                }
            } catch (NumberFormatException e) {
                state.error(Delayed.of(NUMBER_PARSE_FAILURE, e.getMessage()));
                return null;
            }
        }
    }

    private enum ArrayPrefix {
        BYTE(TypeSuffix.BYTE), INT(TypeSuffix.INT, TypeSuffix.BYTE, TypeSuffix.SHORT), LONG(TypeSuffix.LONG, TypeSuffix.BYTE, TypeSuffix.SHORT, TypeSuffix.INT);

        private final TypeSuffix def;
        private final java.util.Set<TypeSuffix> more;

        ArrayPrefix(TypeSuffix def, TypeSuffix... more) {
            this.def = def;
            this.more = java.util.Set.of(more);
        }

        Object create(List<IntegerLiteral> entries, State state) {
            Number[] values = new Number[entries.size()];
            for (int i = 0; i < values.length; i++) {
                IntegerLiteral lit = entries.get(i);
                TypeSuffix type = lit.suffix.type == null ? def : lit.suffix.type == def || more.contains(lit.suffix.type) ? lit.suffix.type : null;
                if (type == null) {
                    state.error(INVALID_ARRAY_ELEMENT_TYPE);
                    return null;
                }
                values[i] = (Number) lit.create(type, state);
                if (values[i] == null) return null;
            }
            return switch (this) {
                case BYTE -> {
                    byte[] a = new byte[values.length];
                    for (int i = 0; i < a.length; i++) a[i] = values[i].byteValue();
                    yield a;
                }
                case INT -> {
                    int[] a = new int[values.length];
                    for (int i = 0; i < a.length; i++) a[i] = values[i].intValue();
                    yield a;
                }
                case LONG -> {
                    long[] a = new long[values.length];
                    for (int i = 0; i < a.length; i++) a[i] = values[i].longValue();
                    yield a;
                }
            };
        }
    }

    private static void clean(StringBuilder b, String s) {
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) != '_') b.append(s.charAt(i));
    }

    /** 바닐라 escapeControlCharacters: 따옴표 글에 적을 때의 제어 문자 이름. 그대로 적을 글자는 null. */
    public static String escapeControlCharacters(char c) {
        return switch (c) {
            case '\b' -> "b";
            case '\t' -> "t";
            case '\n' -> "n";
            case '\f' -> "f";
            case '\r' -> "r";
            default -> c < ' ' ? "x" + HexFormat.of().withUpperCase().toHexDigits((byte) c) : null;
        };
    }

    private static boolean canStartNumber(char c) { return c == '+' || c == '-' || c == '.' || c >= '0' && c <= '9'; }

    private static boolean isHex(char c) { return c >= '0' && c <= '9' || c >= 'A' && c <= 'F' || c >= 'a' && c <= 'f'; }

    private static Object createFloat(Sign sign, String whole, String fraction, Signed exponent, TypeSuffix suffix, State state) {
        StringBuilder b = new StringBuilder();
        sign.append(b);
        if (whole != null) clean(b, whole);
        if (fraction != null) {
            b.append('.');
            clean(b, fraction);
        }
        if (exponent != null) {
            b.append('e');
            exponent.sign.append(b);
            clean(b, exponent.value);
        }
        try {
            String s = b.toString();
            if (suffix == TypeSuffix.FLOAT) {
                float f = Float.parseFloat(s);
                if (Float.isFinite(f)) return f == 0.0F ? 0.0F : f;
            } else if (suffix == null || suffix == TypeSuffix.DOUBLE) {
                double d = Double.parseDouble(s);
                if (Double.isFinite(d)) return d == 0.0 ? 0.0 : d;
            } else {
                state.error(EXPECTED_FLOAT_TYPE);
                return null;
            }
            state.error(INFINITY);
            return null;
        } catch (NumberFormatException e) {
            state.error(Delayed.of(NUMBER_PARSE_FAILURE, e.getMessage()));
            return null;
        }
    }

    private static Object builtin(String name, List<Object> args, State state) {
        if (name.equals("bool") && args.size() == 1) {
            if (args.get(0) instanceof Number n) return (byte) (n.byteValue() != 0 ? 1 : 0);
            state.error(EXPECTED_NUMBER_OR_BOOLEAN);
            return null;
        }
        if (name.equals("uuid") && args.size() == 1) {
            if (args.get(0) instanceof String s) {
                try {
                    UUID u = UUID.fromString(s);
                    long most = u.getMostSignificantBits(), least = u.getLeastSignificantBits();
                    return new int[] {(int) (most >> 32), (int) most, (int) (least >> 32), (int) least};
                } catch (IllegalArgumentException e) {
                    state.error(EXPECTED_STRING_UUID);
                    return null;
                }
            }
            state.error(EXPECTED_STRING_UUID);
            return null;
        }
        state.error(Delayed.of(NO_SUCH_OPERATION, name + "/" + args.size()));
        return null;
    }

    private static final Entry<Object> TOP = build();

    private static Term chr(char... c) { return Packrat.character(c); }

    private static Term seq(Term... t) { return Packrat.sequence(t); }

    private static Term alt(Term... t) { return Packrat.alternative(t); }

    private static Term opt(Term t) { return Packrat.optional(t); }

    private static <T> Term mark(Atom<T> a, T v) { return Packrat.marker(a, v); }

    private static Entry<Object> build() {
        Dictionary d = new Dictionary();
        Atom<Sign> sign = Atom.of("sign");
        d.rule(sign, alt(seq(chr('+'), mark(sign, Sign.PLUS)), seq(chr('-'), mark(sign, Sign.MINUS))), s -> s.getOrThrow(sign));

        Atom<IntegerSuffix> intSuffix = Atom.of("integer_suffix");
        d.rule(intSuffix, alt(
                seq(chr('u', 'U'), alt(
                        seq(chr('b', 'B'), mark(intSuffix, new IntegerSuffix(false, TypeSuffix.BYTE))),
                        seq(chr('s', 'S'), mark(intSuffix, new IntegerSuffix(false, TypeSuffix.SHORT))),
                        seq(chr('i', 'I'), mark(intSuffix, new IntegerSuffix(false, TypeSuffix.INT))),
                        seq(chr('l', 'L'), mark(intSuffix, new IntegerSuffix(false, TypeSuffix.LONG))))),
                seq(chr('s', 'S'), alt(
                        seq(chr('b', 'B'), mark(intSuffix, new IntegerSuffix(true, TypeSuffix.BYTE))),
                        seq(chr('s', 'S'), mark(intSuffix, new IntegerSuffix(true, TypeSuffix.SHORT))),
                        seq(chr('i', 'I'), mark(intSuffix, new IntegerSuffix(true, TypeSuffix.INT))),
                        seq(chr('l', 'L'), mark(intSuffix, new IntegerSuffix(true, TypeSuffix.LONG))))),
                seq(chr('b', 'B'), mark(intSuffix, new IntegerSuffix(null, TypeSuffix.BYTE))),
                seq(chr('s', 'S'), mark(intSuffix, new IntegerSuffix(null, TypeSuffix.SHORT))),
                seq(chr('i', 'I'), mark(intSuffix, new IntegerSuffix(null, TypeSuffix.INT))),
                seq(chr('l', 'L'), mark(intSuffix, new IntegerSuffix(null, TypeSuffix.LONG)))),
                s -> s.getOrThrow(intSuffix));

        Atom<String> binary = Atom.of("binary_numeral");
        d.put(binary, Packrat.numberRun(c -> c == '0' || c == '1' || c == '_', EXPECTED_BINARY, UNDERSCORE_NOT_ALLOWED));
        Atom<String> decimal = Atom.of("decimal_numeral");
        d.put(decimal, Packrat.numberRun(c -> c >= '0' && c <= '9' || c == '_', EXPECTED_DECIMAL, UNDERSCORE_NOT_ALLOWED));
        Atom<String> hex = Atom.of("hex_numeral");
        d.put(hex, Packrat.numberRun(c -> isHex(c) || c == '_', EXPECTED_HEX, UNDERSCORE_NOT_ALLOWED));

        Atom<IntegerLiteral> integer = Atom.of("integer_literal");
        Entry<IntegerLiteral> integerRule = d.rule(integer, seq(
                opt(d.named(sign)),
                alt(
                        seq(chr('0'), Packrat.cut(), alt(
                                seq(chr('x', 'X'), Packrat.cut(), d.named(hex)),
                                seq(chr('b', 'B'), d.named(binary)),
                                seq(d.named(decimal), Packrat.cut(), Packrat.fail(LEADING_ZERO)),
                                mark(decimal, "0"))),
                        d.named(decimal)),
                opt(d.named(intSuffix))),
                s -> {
                    IntegerSuffix suffix = s.getOrDefault(intSuffix, new IntegerSuffix(null, null));
                    Sign sg = s.getOrDefault(sign, Sign.PLUS);
                    String digits = s.get(decimal);
                    if (digits != null) return new IntegerLiteral(sg, Base.DECIMAL, digits, suffix);
                    digits = s.get(hex);
                    if (digits != null) return new IntegerLiteral(sg, Base.HEX, digits, suffix);
                    return new IntegerLiteral(sg, Base.BINARY, s.getOrThrow(binary), suffix);
                });

        Atom<TypeSuffix> floatSuffix = Atom.of("float_type_suffix");
        d.rule(floatSuffix, alt(seq(chr('f', 'F'), mark(floatSuffix, TypeSuffix.FLOAT)), seq(chr('d', 'D'), mark(floatSuffix, TypeSuffix.DOUBLE))),
                s -> s.getOrThrow(floatSuffix));
        Atom<Signed> exponent = Atom.of("float_exponent_part");
        d.rule(exponent, seq(chr('e', 'E'), opt(d.named(sign)), d.named(decimal)),
                s -> new Signed(s.getOrDefault(sign, Sign.PLUS), s.getOrThrow(decimal)));

        Atom<String> whole = Atom.of("float_whole_part");
        Atom<String> fraction = Atom.of("float_fraction_part");
        Atom<Object> floating = Atom.of("float_literal");
        d.complex(floating, seq(
                opt(d.named(sign)),
                alt(
                        seq(d.alias(decimal, whole), chr('.'), Packrat.cut(), opt(d.alias(decimal, fraction)), opt(d.named(exponent)), opt(d.named(floatSuffix))),
                        seq(chr('.'), Packrat.cut(), d.alias(decimal, fraction), opt(d.named(exponent)), opt(d.named(floatSuffix))),
                        seq(d.alias(decimal, whole), d.named(exponent), Packrat.cut(), opt(d.named(floatSuffix))),
                        seq(d.alias(decimal, whole), opt(d.named(exponent)), d.named(floatSuffix)))),
                state -> {
                    Scope s = state.scope;
                    return createFloat(s.getOrDefault(sign, Sign.PLUS), s.get(whole), s.get(fraction), s.get(exponent), s.get(floatSuffix), state);
                });

        Atom<String> hex2 = Atom.of("string_hex_2"), hex4 = Atom.of("string_hex_4"), hex8 = Atom.of("string_hex_8");
        d.put(hex2, Packrat.greedy(2, 2, SnbtGrammar::isHex, Delayed.of(EXPECTED_HEX_ESCAPE, "2")));
        d.put(hex4, Packrat.greedy(4, 4, SnbtGrammar::isHex, Delayed.of(EXPECTED_HEX_ESCAPE, "4")));
        d.put(hex8, Packrat.greedy(8, 8, SnbtGrammar::isHex, Delayed.of(EXPECTED_HEX_ESCAPE, "8")));
        Atom<String> unicodeName = Atom.of("string_unicode_name");
        d.put(unicodeName, state -> {
            StringReader r = state.input;
            String s = r.getString();
            Matcher m = UNICODE_NAME.matcher(s).region(r.getCursor(), s.length());
            if (!m.lookingAt()) {
                state.error(INVALID_CHARACTER_NAME);
                return null;
            }
            r.setCursor(m.end());
            return m.group(0);
        });

        Atom<String> escape = Atom.of("string_escape_sequence");
        d.complex(escape, alt(
                seq(chr('b'), mark(escape, "\b")),
                seq(chr('s'), mark(escape, " ")),
                seq(chr('t'), mark(escape, "\t")),
                seq(chr('n'), mark(escape, "\n")),
                seq(chr('f'), mark(escape, "\f")),
                seq(chr('r'), mark(escape, "\r")),
                seq(chr('\\'), mark(escape, "\\")),
                seq(chr('\''), mark(escape, "'")),
                seq(chr('"'), mark(escape, "\"")),
                seq(chr('x'), d.named(hex2)),
                seq(chr('u'), d.named(hex4)),
                seq(chr('U'), d.named(hex8)),
                seq(chr('N'), chr('{'), d.named(unicodeName), chr('}'))),
                state -> {
                    Scope s = state.scope;
                    String plain = s.getAny(escape);
                    if (plain != null) return plain;
                    String digits = s.getAny(hex2, hex4, hex8);
                    if (digits != null) {
                        int cp = HexFormat.fromHexDigits(digits);
                        if (!Character.isValidCodePoint(cp)) {
                            state.error(Delayed.of(INVALID_CODEPOINT, String.format(Locale.ROOT, "U+%08X", cp)));
                            return null;
                        }
                        return Character.toString(cp);
                    }
                    try {
                        return Character.toString(Character.codePointOf(s.getOrThrow(unicodeName)));
                    } catch (IllegalArgumentException e) {
                        state.error(INVALID_CHARACTER_NAME);
                        return null;
                    }
                });

        Atom<String> plain = Atom.of("string_plain_contents");
        d.put(plain, Packrat.greedy(1, Integer.MAX_VALUE, c -> c != '"' && c != '\'' && c != '\\', INVALID_STRING_CONTENTS));
        Atom<List<String>> chunks = Atom.of("string_chunks");
        Atom<String> contents = Atom.of("string_contents");
        Atom<String> singleChunk = Atom.of("single_quoted_string_chunk");
        Entry<String> singleChunkRule = d.rule(singleChunk, alt(
                d.alias(plain, contents),
                seq(chr('\\'), d.alias(escape, contents)),
                seq(chr('"'), mark(contents, "\""))),
                s -> s.getOrThrow(contents));
        Atom<String> singleContents = Atom.of("single_quoted_string_contents");
        d.rule(singleContents, Packrat.repeated(singleChunkRule, chunks), s -> String.join("", s.getOrThrow(chunks)));
        Atom<String> doubleChunk = Atom.of("double_quoted_string_chunk");
        Entry<String> doubleChunkRule = d.rule(doubleChunk, alt(
                d.alias(plain, contents),
                seq(chr('\\'), d.alias(escape, contents)),
                seq(chr('\''), mark(contents, "'"))),
                s -> s.getOrThrow(contents));
        Atom<String> doubleContents = Atom.of("double_quoted_string_contents");
        d.rule(doubleContents, Packrat.repeated(doubleChunkRule, chunks), s -> String.join("", s.getOrThrow(chunks)));
        Atom<String> quoted = Atom.of("quoted_string_literal");
        d.rule(quoted, alt(
                seq(chr('"'), Packrat.cut(), opt(d.alias(doubleContents, contents)), chr('"')),
                seq(chr('\''), opt(d.alias(singleContents, contents)), chr('\''))),
                s -> s.getOrThrow(contents));
        Atom<String> unquoted = Atom.of("unquoted_string");
        d.put(unquoted, state -> {
            state.input.skipWhitespace();
            int at = state.mark();
            String s = state.input.readUnquotedString();
            if (s.isEmpty()) {
                state.error(at, EXPECTED_UNQUOTED_STRING);
                return null;
            }
            return s;
        });

        Atom<Object> literal = Atom.of("literal");
        Atom<List<Object>> arguments = Atom.of("arguments");
        d.rule(arguments, Packrat.separated(d.forward(literal), arguments, chr(',')), s -> s.getOrThrow(arguments));

        Atom<Object> unquotedOrBuiltin = Atom.of("unquoted_string_or_builtin");
        d.complex(unquotedOrBuiltin, seq(d.named(unquoted), opt(seq(chr('('), d.named(arguments), chr(')')))), state -> {
            Scope s = state.scope;
            String word = s.getOrThrow(unquoted);
            if (!word.isEmpty() && !canStartNumber(word.charAt(0))) {
                List<Object> args = s.get(arguments);
                if (args != null) return builtin(word, args, state);
                if (word.equalsIgnoreCase("true")) return (byte) 1;
                return word.equalsIgnoreCase("false") ? (Object) (byte) 0 : word;
            }
            state.error(INVALID_UNQUOTED_START);
            return null;
        });

        Atom<String> key = Atom.of("map_key");
        d.rule(key, alt(d.named(quoted), d.named(unquoted)), s -> s.getAny(quoted, unquoted));
        Atom<Map.Entry<String, Object>> mapEntry = Atom.of("map_entry");
        Entry<Map.Entry<String, Object>> mapEntryRule = d.complex(mapEntry, seq(d.named(key), chr(':'), d.named(literal)), state -> {
            String k = state.scope.getOrThrow(key);
            if (k.isEmpty()) {
                state.error(EMPTY_KEY);
                return null;
            }
            return Map.entry(k, state.scope.getOrThrow(literal));
        });
        Atom<List<Map.Entry<String, Object>>> mapEntries = Atom.of("map_entries");
        d.rule(mapEntries, Packrat.separated(mapEntryRule, mapEntries, chr(',')), s -> s.getOrThrow(mapEntries));
        Atom<Object> map = Atom.of("map_literal");
        d.rule(map, seq(chr('{'), d.named(mapEntries), chr('}')), s -> {
            NbtCompound c = new NbtCompound();
            for (Map.Entry<String, Object> e : s.getOrThrow(mapEntries)) c.put(e.getKey(), e.getValue());
            return c;
        });

        Atom<List<Object>> listEntries = Atom.of("list_entries");
        d.rule(listEntries, Packrat.separated(d.forward(literal), listEntries, chr(',')), s -> s.getOrThrow(listEntries));
        Atom<ArrayPrefix> prefix = Atom.of("array_prefix");
        d.rule(prefix, alt(
                seq(chr('B'), mark(prefix, ArrayPrefix.BYTE)),
                seq(chr('L'), mark(prefix, ArrayPrefix.LONG)),
                seq(chr('I'), mark(prefix, ArrayPrefix.INT))),
                s -> s.getOrThrow(prefix));
        Atom<List<IntegerLiteral>> arrayEntries = Atom.of("int_array_entries");
        d.rule(arrayEntries, Packrat.separated(integerRule, arrayEntries, chr(',')), s -> s.getOrThrow(arrayEntries));
        Atom<Object> list = Atom.of("list_literal");
        d.complex(list, seq(chr('['), alt(seq(d.named(prefix), chr(';'), d.named(arrayEntries)), d.named(listEntries)), chr(']')), state -> {
            ArrayPrefix p = state.scope.get(prefix);
            if (p != null) return p.create(state.scope.getOrThrow(arrayEntries), state);
            NbtList out = new NbtList(NbtIo.TAG_END);
            for (Object o : state.scope.getOrThrow(listEntries)) out.add(o);
            return out;
        });

        Term number = seq(Packrat.lookahead(Packrat.anyOf(SnbtGrammar::canStartNumber)), alt(d.alias(floating, literal), d.named(integer)));
        Term any = alt(
                number,
                seq(Packrat.lookahead(chr('"', '\'')), Packrat.cut(), d.named(quoted)),
                seq(Packrat.lookahead(chr('{')), Packrat.cut(), d.alias(map, literal)),
                seq(Packrat.lookahead(chr('[')), Packrat.cut(), d.alias(list, literal)),
                d.alias(unquotedOrBuiltin, literal));
        Entry<Object> top = d.forward(literal);
        Packrat.Rule<Object> body = state -> {
            Scope s = state.scope;
            String text = s.get(quoted);
            if (text != null) return text;
            IntegerLiteral lit = s.get(integer);
            return lit != null ? lit.create(state) : s.getOrThrow(literal);
        };
        d.put(literal, state -> {
            if (++state.depth > NbtIo.MAX_DEPTH + 1) throw new Packrat.TooDeep();
            Scope scope = state.scope;
            scope.pushFrame();
            try {
                return any.parse(state, scope, Packrat.Control.UNBOUND) ? body.parse(state) : null;
            } finally {
                scope.popFrame();
                state.depth--;
            }
        });
        d.checkAllBound();
        return top;
    }

    /** 태그 하나를 읽고 커서를 그 끝에 둔다(바닐라 Grammar.parseForCommands). */
    public static Object parse(StringReader reader) throws CommandSyntaxException {
        return new State(reader).parseTop(TOP);
    }
}
