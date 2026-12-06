package com.mojang.brigadier.tree;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.RedirectModifier;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class ArgumentCommandNode<S, T> extends CommandNode<S> {
    private final String name;
    private final ArgumentType<T> type;
    private final SuggestionProvider<S> customSuggestions;

    public ArgumentCommandNode(String name, ArgumentType<T> type, Command<S> command, Predicate<S> requirement, CommandNode<S> redirect,
                               RedirectModifier<S> modifier, boolean forks, SuggestionProvider<S> customSuggestions) {
        super(command, requirement, redirect, modifier, forks);
        this.name = name;
        this.type = type;
        this.customSuggestions = customSuggestions;
    }

    public ArgumentType<T> getType() { return type; }

    @Override public String getName() { return name; }

    @Override public String getUsageText() { return "<" + name + ">"; }

    public SuggestionProvider<S> getCustomSuggestions() { return customSuggestions; }

    @Override public void parse(StringReader reader, CommandContextBuilder<S> contextBuilder) { throw new UnsupportedOperationException("stub"); }

    @Override
    public CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) throws CommandSyntaxException {
        return customSuggestions == null ? type.listSuggestions(context, builder) : customSuggestions.getSuggestions(context, builder);
    }

    @Override
    public RequiredArgumentBuilder<S, T> createBuilder() {
        RequiredArgumentBuilder<S, T> b = RequiredArgumentBuilder.argument(name, type);
        b.requires(getRequirement());
        b.forward(getRedirect(), getRedirectModifier(), isFork());
        b.suggests(customSuggestions);
        if (getCommand() != null) b.executes(getCommand());
        return b;
    }

    @Override protected String getSortedKey() { return name; }

    @Override public Collection<String> getExamples() { return type.getExamples(); }

    @Override public String toString() { return "<argument " + name + ":" + type + ">"; }
}
