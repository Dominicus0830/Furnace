package com.mojang.brigadier.tree;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class RootCommandNode<S> extends CommandNode<S> {
    public RootCommandNode() { super(null, c -> true, null, s -> List.of(s.getSource()), false); }

    @Override public String getName() { return ""; }

    @Override public String getUsageText() { return ""; }

    @Override public void parse(StringReader reader, CommandContextBuilder<S> contextBuilder) {}

    @Override
    public CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) { return Suggestions.empty(); }

    @Override public ArgumentBuilder<S, ?> createBuilder() { throw new IllegalStateException("Cannot convert root into a builder"); }

    @Override protected String getSortedKey() { return ""; }

    @Override public Collection<String> getExamples() { return List.of(); }

    @Override public String toString() { return "<root>"; }
}
