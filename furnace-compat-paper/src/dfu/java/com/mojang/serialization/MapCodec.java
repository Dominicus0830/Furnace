package com.mojang.serialization;

/** DataFixerUpper 대역(컴파일 전용) — 형식 인자로만 쓴다. */
public abstract class MapCodec<A> {

    public Codec<A> codec() { throw new UnsupportedOperationException("dfu stub"); }

    /** 실행 때는 진짜 DFU 의 같은 메서드(값 없이 늘 그 값을 읽는 코덱). */
    public static <A> MapCodec<A> unit(java.util.function.Supplier<A> defaultValue) { throw new UnsupportedOperationException("dfu stub"); }

    /** 실행 때는 진짜 DFU 의 같은 메서드(두 함수로 형식을 바꾼 코덱). */
    public <S> MapCodec<S> xmap(java.util.function.Function<? super A, ? extends S> to, java.util.function.Function<? super S, ? extends A> from) {
        throw new UnsupportedOperationException("dfu stub");
    }
}
