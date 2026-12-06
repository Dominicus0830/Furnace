package com.mojang.brigadier.arguments;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class BoolArgumentType implements ArgumentType<Boolean> {
    private static final Collection<String> EXAMPLES = List.of("true", "false");

    private BoolArgumentType() {}

    public static BoolArgumentType bool() { return new BoolArgumentType(); }

    public static boolean getBool(CommandContext<?> context, String name) { return context.getArgument(name, Boolean.class); }

    @Override
    public Boolean parse(StringReader reader) throws CommandSyntaxException { return reader.readBoolean(); }

    @Override
    public <S> CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        if ("true".startsWith(builder.getRemainingLowerCase())) builder.suggest("true");
        if ("false".startsWith(builder.getRemainingLowerCase())) builder.suggest("false");
        return builder.buildFuture();
    }

    @Override
    public Collection<String> getExamples() { return EXAMPLES; }
}
