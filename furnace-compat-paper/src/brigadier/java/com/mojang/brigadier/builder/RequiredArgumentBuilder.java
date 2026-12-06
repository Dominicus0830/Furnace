package com.mojang.brigadier.builder;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class RequiredArgumentBuilder<S, T> extends ArgumentBuilder<S, RequiredArgumentBuilder<S, T>> {
    private final String name;
    private final ArgumentType<T> type;
    private SuggestionProvider<S> suggestionsProvider;

    private RequiredArgumentBuilder(String name, ArgumentType<T> type) {
        this.name = name;
        this.type = type;
    }

    public static <S, T> RequiredArgumentBuilder<S, T> argument(String name, ArgumentType<T> type) { return new RequiredArgumentBuilder<>(name, type); }

    public RequiredArgumentBuilder<S, T> suggests(SuggestionProvider<S> provider) { this.suggestionsProvider = provider; return getThis(); }

    public SuggestionProvider<S> getSuggestionsProvider() { return suggestionsProvider; }

    @Override protected RequiredArgumentBuilder<S, T> getThis() { return this; }

    public ArgumentType<T> getType() { return type; }

    public String getName() { return name; }

    @Override
    public ArgumentCommandNode<S, T> build() {
        ArgumentCommandNode<S, T> result = new ArgumentCommandNode<>(name, type, getCommand(), getRequirement(), getRedirect(), getRedirectModifier(), isFork(), suggestionsProvider);
        for (CommandNode<S> argument : getArguments()) result.addChild(argument);
        return result;
    }
}
