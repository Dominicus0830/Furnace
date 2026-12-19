package com.mojang.brigadier;

import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import java.util.Collections;
import java.util.Map;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class ParseResults<S> {
    private final CommandContextBuilder<S> context;
    private final Map<CommandNode<S>, CommandSyntaxException> exceptions;
    private final ImmutableStringReader reader;

    public ParseResults(CommandContextBuilder<S> context, ImmutableStringReader reader, Map<CommandNode<S>, CommandSyntaxException> exceptions) {
        this.context = context;
        this.reader = reader;
        this.exceptions = exceptions;
    }

    public ParseResults(CommandContextBuilder<S> context) { this(context, new StringReader(""), Collections.emptyMap()); }

    public CommandContextBuilder<S> getContext() { return context; }

    public ImmutableStringReader getReader() { return reader; }

    public Map<CommandNode<S>, CommandSyntaxException> getExceptions() { return exceptions; }
}
