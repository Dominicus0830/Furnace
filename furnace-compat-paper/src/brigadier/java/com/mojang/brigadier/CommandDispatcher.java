package com.mojang.brigadier;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;

/**
 * Brigadier 1.1.8 대역(컴파일·시험 전용) — 등록과 루트만. 파싱·실행은 진짜 라이브러리(서버가 붙이는 brigadier 묶음)가 한다.
 * 파싱·실행·자동완성 메서드는 서명만 있다(덮어쓰는 하위 클래스 컴파일용 — 대역에서 부르면 던진다).
 */
public class CommandDispatcher<S> {
    public static final String ARGUMENT_SEPARATOR = " ";
    public static final char ARGUMENT_SEPARATOR_CHAR = ' ';

    private final RootCommandNode<S> root;

    public CommandDispatcher(RootCommandNode<S> root) { this.root = root; }

    public CommandDispatcher() { this(new RootCommandNode<>()); }

    public LiteralCommandNode<S> register(LiteralArgumentBuilder<S> command) {
        LiteralCommandNode<S> build = command.build();
        root.addChild(build);
        return build;
    }

    public void setConsumer(ResultConsumer<S> consumer) { throw new UnsupportedOperationException("brigadier stub"); }

    public RootCommandNode<S> getRoot() { return root; }

    public int execute(String input, S source) throws CommandSyntaxException { return execute(new StringReader(input), source); }

    public int execute(StringReader input, S source) throws CommandSyntaxException { return execute(parse(input, source)); }

    public int execute(ParseResults<S> parse) throws CommandSyntaxException { throw new UnsupportedOperationException("brigadier stub"); }

    public ParseResults<S> parse(String command, S source) { return parse(new StringReader(command), source); }

    public ParseResults<S> parse(StringReader command, S source) { throw new UnsupportedOperationException("brigadier stub"); }

    public java.util.concurrent.CompletableFuture<Suggestions> getCompletionSuggestions(ParseResults<S> parse) {
        return getCompletionSuggestions(parse, parse.getReader().getTotalLength());
    }

    public java.util.concurrent.CompletableFuture<Suggestions> getCompletionSuggestions(ParseResults<S> parse, int cursor) {
        throw new UnsupportedOperationException("brigadier stub");
    }
}
