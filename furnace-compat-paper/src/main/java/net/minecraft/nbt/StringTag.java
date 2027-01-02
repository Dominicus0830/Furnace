package net.minecraft.nbt;

import java.util.Objects;
import java.util.Optional;

/** 문자열 태그(불변). toString 은 따옴표·이스케이프를 붙인 SNBT. */
public record StringTag(String value) implements PrimitiveTag {

    public static final TagType<StringTag> TYPE = new TagType.VariableSize<>() {
        @Override public String getName() { return "STRING"; }
        @Override public String getPrettyName() { return "TAG_String"; }
    };

    private static final StringTag EMPTY = new StringTag("");

    public StringTag {
        Objects.requireNonNull(value, "Null string not allowed");
    }

    public static StringTag valueOf(String v) { return v.isEmpty() ? EMPTY : new StringTag(v); }

    /** 바닐라 SNBT 따옴표 규칙(내용에 덜 걸리는 따옴표). */
    public static String quoteAndEscape(String s) { return org.domi.furnace.api.nbt.Snbt.write(s); }

    @Override
    public byte getId() { return TAG_STRING; }

    @Override
    public TagType<StringTag> getType() { return TYPE; }

    /** 바닐라: 메모리 크기 어림(NbtAccounter 가 쓰는 값과 같은 셈). */
    @Override
    public int sizeInBytes() { return 36 + 2 * value.length(); }

    @Override
    public StringTag copy() { return this; }

    @Override
    public Optional<String> asString() { return Optional.of(value); }

    @Override
    public String toString() { return quoteAndEscape(value); }
}
