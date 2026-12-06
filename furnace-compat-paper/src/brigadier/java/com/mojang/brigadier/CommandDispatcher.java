package com.mojang.brigadier;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;

/** Brigadier 1.3.10 대역(컴파일·시험 전용) — 등록과 루트만. 파싱·실행은 진짜 라이브러리(서버가 붙이는 brigadier 묶음)가 한다. */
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

    public RootCommandNode<S> getRoot() { return root; }
}
