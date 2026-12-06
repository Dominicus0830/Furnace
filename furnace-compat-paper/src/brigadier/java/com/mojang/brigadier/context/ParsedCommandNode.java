package com.mojang.brigadier.context;

import com.mojang.brigadier.tree.CommandNode;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class ParsedCommandNode<S> {
    private final CommandNode<S> node;
    private final StringRange range;

    public ParsedCommandNode(CommandNode<S> node, StringRange range) {
        this.node = node;
        this.range = range;
    }

    public CommandNode<S> getNode() { return node; }

    public StringRange getRange() { return range; }

    @Override
    public String toString() { return node + "@" + range; }
}
