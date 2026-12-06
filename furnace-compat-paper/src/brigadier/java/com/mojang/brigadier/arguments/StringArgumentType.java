package com.mojang.brigadier.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Arrays;
import java.util.Collection;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class StringArgumentType implements ArgumentType<String> {
    private final StringType type;

    private StringArgumentType(StringType type) { this.type = type; }

    public static StringArgumentType word() { return new StringArgumentType(StringType.SINGLE_WORD); }

    public static StringArgumentType string() { return new StringArgumentType(StringType.QUOTABLE_PHRASE); }

    public static StringArgumentType greedyString() { return new StringArgumentType(StringType.GREEDY_PHRASE); }

    public static String getString(CommandContext<?> context, String name) { return context.getArgument(name, String.class); }

    public StringType getType() { return type; }

    @Override
    public String parse(StringReader reader) throws CommandSyntaxException {
        if (type == StringType.GREEDY_PHRASE) {
            String text = reader.getRemaining();
            reader.setCursor(reader.getTotalLength());
            return text;
        }
        if (type == StringType.SINGLE_WORD) return reader.readUnquotedString();
        return reader.readString();
    }

    @Override
    public Collection<String> getExamples() { return type.getExamples(); }

    public enum StringType {
        SINGLE_WORD("word", "words_with_underscores"),
        QUOTABLE_PHRASE("\"quoted phrase\"", "word", "\"\""),
        GREEDY_PHRASE("word", "words with spaces", "\"and symbols\"");

        private final Collection<String> examples;

        StringType(String... examples) { this.examples = Arrays.asList(examples); }

        public Collection<String> getExamples() { return examples; }
    }
}
