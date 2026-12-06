package com.mojang.brigadier.suggestion;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.context.StringRange;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class Suggestion implements Comparable<Suggestion> {
    private final StringRange range;
    private final String text;
    private final Message tooltip;

    public Suggestion(StringRange range, String text) { this(range, text, null); }

    public Suggestion(StringRange range, String text, Message tooltip) {
        this.range = range;
        this.text = text;
        this.tooltip = tooltip;
    }

    public StringRange getRange() { return range; }

    public String getText() { return text; }

    public Message getTooltip() { return tooltip; }

    public String apply(String input) {
        if (range.getStart() == 0 && range.getEnd() == input.length()) return text;
        StringBuilder result = new StringBuilder();
        if (range.getStart() > 0) result.append(input, 0, range.getStart());
        result.append(text);
        if (range.getEnd() < input.length()) result.append(input.substring(range.getEnd()));
        return result.toString();
    }

    public Suggestion expand(String command, StringRange range) {
        if (range.equals(this.range)) return this;
        StringBuilder result = new StringBuilder();
        if (range.getStart() < this.range.getStart()) result.append(command, range.getStart(), this.range.getStart());
        result.append(text);
        if (range.getEnd() > this.range.getEnd()) result.append(command, this.range.getEnd(), range.getEnd());
        return new Suggestion(range, result.toString(), tooltip);
    }

    @Override
    public int compareTo(Suggestion o) { return text.compareTo(o.text); }

    public int compareToIgnoreCase(Suggestion b) { return text.compareToIgnoreCase(b.text); }

    @Override
    public boolean equals(Object o) {
        return o instanceof Suggestion s && range.equals(s.range) && text.equals(s.text) && java.util.Objects.equals(tooltip, s.tooltip);
    }

    @Override
    public int hashCode() { return java.util.Objects.hash(range, text, tooltip); }

    @Override
    public String toString() { return "Suggestion{range=" + range + ", text='" + text + "', tooltip='" + tooltip + "'}"; }
}
