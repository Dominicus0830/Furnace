package com.mojang.brigadier.context;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class ParsedArgument<S, T> {
    private final StringRange range;
    private final T result;

    public ParsedArgument(int start, int end, T result) {
        this.range = StringRange.between(start, end);
        this.result = result;
    }

    public StringRange getRange() { return range; }

    public T getResult() { return result; }
}
