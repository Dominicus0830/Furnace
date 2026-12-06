package com.mojang.serialization;

/** DataFixerUpper 대역(컴파일 전용) — 형식 인자로만 쓴다. */
public abstract class MapCodec<A> {

    /** 실행 때는 진짜 DFU 의 같은 메서드(값 없이 늘 그 값을 읽는 코덱). */
    public static <A> MapCodec<A> unit(java.util.function.Supplier<A> defaultValue) { throw new UnsupportedOperationException("dfu stub"); }
}
