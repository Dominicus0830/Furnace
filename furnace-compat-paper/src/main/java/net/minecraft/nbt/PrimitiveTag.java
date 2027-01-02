package net.minecraft.nbt;

/** 불변 값 태그(수·문자열): 사본은 자기 자신이다. */
public sealed interface PrimitiveTag extends Tag permits NumericTag, StringTag {
    @Override
    default Tag copy() { return this; }
}
