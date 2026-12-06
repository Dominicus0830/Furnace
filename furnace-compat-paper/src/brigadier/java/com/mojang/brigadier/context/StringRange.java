package com.mojang.brigadier.context;

import com.mojang.brigadier.ImmutableStringReader;

/** Brigadier 1.3.10 대역(컴파일·시험 전용). */
public class StringRange {
    private final int start;
    private final int end;

    public StringRange(int start, int end) {
        this.start = start;
        this.end = end;
    }

    public static StringRange at(int pos) { return new StringRange(pos, pos); }

    public static StringRange between(int start, int end) { return new StringRange(start, end); }

    public static StringRange encompassing(StringRange a, StringRange b) {
        return new StringRange(Math.min(a.getStart(), b.getStart()), Math.max(a.getEnd(), b.getEnd()));
    }

    public int getStart() { return start; }

    public int getEnd() { return end; }

    public String get(ImmutableStringReader reader) { return reader.getString().substring(start, end); }

    public String get(String string) { return string.substring(start, end); }

    public boolean isEmpty() { return start == end; }

    public int getLength() { return end - start; }

    @Override
    public boolean equals(Object o) { return o instanceof StringRange r && r.start == start && r.end == end; }

    @Override
    public int hashCode() { return 31 * start + end; }

    @Override
    public String toString() { return "StringRange{start=" + start + ", end=" + end + "}"; }
}
