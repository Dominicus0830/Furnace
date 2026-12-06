package com.mojang.brigadier.suggestion;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;

/** Brigadier 1.3.10 대역(컴파일·시험 전용): 숫자 후보(숫자 순 정렬). */
public class IntegerSuggestion extends Suggestion {
    private final int value;

    public IntegerSuggestion(StringRange range, int value) { this(range, value, null); }

    public IntegerSuggestion(StringRange range, int value, Message tooltip) {
        super(range, Integer.toString(value), tooltip);
        this.value = value;
    }

    public int getValue() { return value; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IntegerSuggestion that)) return false;
        return value == that.value && super.equals(o);
    }

    @Override
    public int hashCode() { return java.util.Objects.hash(super.hashCode(), value); }

    @Override
    public String toString() { return "IntegerSuggestion{value=" + value + ", range=" + getRange() + ", text='" + getText() + "', tooltip='" + getTooltip() + "'}"; }

    @Override
    public int compareTo(Suggestion o) {
        if (o instanceof IntegerSuggestion i) return Integer.compare(value, i.value);
        return super.compareTo(o);
    }

    @Override
    public int compareToIgnoreCase(Suggestion b) { return compareTo(b); }
}
