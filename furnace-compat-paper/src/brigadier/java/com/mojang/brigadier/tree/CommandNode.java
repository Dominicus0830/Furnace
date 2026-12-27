package com.mojang.brigadier.tree;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.RedirectModifier;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.context.CommandContextBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/** Brigadier 1.1.8 대역(컴파일·시험 전용). 자식 합치기는 진짜와 같다(같은 이름이면 실행기를 덮고 손자를 합친다). */
public abstract class CommandNode<S> implements Comparable<CommandNode<S>> {
    private final Map<String, CommandNode<S>> children = new LinkedHashMap<>();
    /** Paper 처럼 public 이고 바꿀 수 있다(진짜 jar 는 BrigadierPatch 가 연다). */
    public Predicate<S> requirement;
    private final CommandNode<S> redirect;
    private final RedirectModifier<S> modifier;
    private final boolean forks;
    private Command<S> command;

    protected CommandNode(Command<S> command, Predicate<S> requirement, CommandNode<S> redirect, RedirectModifier<S> modifier, boolean forks) {
        this.command = command;
        this.requirement = requirement;
        this.redirect = redirect;
        this.modifier = modifier;
        this.forks = forks;
    }

    public Command<S> getCommand() { return command; }

    public Collection<CommandNode<S>> getChildren() { return children.values(); }

    public CommandNode<S> getChild(String name) { return children.get(name); }

    public CommandNode<S> getRedirect() { return redirect; }

    public RedirectModifier<S> getRedirectModifier() { return modifier; }

    public boolean canUse(S source) { return requirement.test(source); }

    public void addChild(CommandNode<S> node) {
        if (node instanceof RootCommandNode) throw new UnsupportedOperationException("Cannot add a RootCommandNode as a child to any other CommandNode");
        CommandNode<S> child = children.get(node.getName());
        if (child != null) {
            if (node.getCommand() != null) child.command = node.getCommand();
            for (CommandNode<S> grandchild : node.getChildren()) child.addChild(grandchild);
        } else {
            children.put(node.getName(), node);
        }
    }

    /** Paper 가 더한 필드·메서드(진짜 jar 에는 BrigadierPatch 가 넣는다). */
    public LiteralCommandNode<S> clientNode;

    public void removeCommand(String name) { children.remove(name); }

    public Predicate<S> getRequirement() { return requirement; }

    public boolean isFork() { return forks; }

    public abstract String getName();

    public abstract String getUsageText();

    public abstract void parse(StringReader reader, CommandContextBuilder<S> contextBuilder) throws CommandSyntaxException;

    public abstract CompletableFuture<Suggestions> listSuggestions(CommandContext<S> context, SuggestionsBuilder builder) throws CommandSyntaxException;

    public abstract ArgumentBuilder<S, ?> createBuilder();

    protected abstract String getSortedKey();

    public abstract Collection<String> getExamples();

    @Override
    public int compareTo(CommandNode<S> o) {
        if (this instanceof LiteralCommandNode == o instanceof LiteralCommandNode) return getSortedKey().compareTo(o.getSortedKey());
        return o instanceof LiteralCommandNode ? 1 : -1;
    }
}
