package com.mojang.brigadier.tree;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.RedirectModifier;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class LiteralCommandNode<S> extends CommandNode<S> {
    private final String literal;

    public LiteralCommandNode(String literal, Command<S> command, Predicate<S> requirement, CommandNode<S> redirect, RedirectModifier<S> modifier, boolean forks) {
        super(command, requirement, redirect, modifier, forks);
        this.literal = literal;
    }

    public String getLiteral() { return literal; }

    @Override public String getName() { return literal; }

    @Override public void parse(StringReader reader, CommandContextBuilder<S> contextBuilder) { throw new UnsupportedOperationException("stub"); }

    @Override
    public CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) {
        if (literal.toLowerCase(Locale.ROOT).startsWith(builder.getRemainingLowerCase())) return builder.suggest(literal).buildFuture();
        return Suggestions.empty();
    }

    @Override public String getUsageText() { return literal; }

    @Override
    public LiteralArgumentBuilder<S> createBuilder() {
        LiteralArgumentBuilder<S> b = LiteralArgumentBuilder.literal(literal);
        b.requires(getRequirement());
        b.forward(getRedirect(), getRedirectModifier(), isFork());
        if (getCommand() != null) b.executes(getCommand());
        return b;
    }

    @Override protected String getSortedKey() { return literal; }

    @Override public Collection<String> getExamples() { return List.of(literal); }

    @Override public String toString() { return "<literal " + literal + ">"; }
}
