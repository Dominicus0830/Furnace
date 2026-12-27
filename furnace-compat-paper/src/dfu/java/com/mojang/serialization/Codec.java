package com.mojang.serialization;

/** DataFixerUpper 6.0.8 대역(컴파일 전용, jar 에 넣지 않는다 — 실행 때는 서버 제공 라이브러리 묶음 datafixerupper 의 진짜). 호환 계층이 쓰는 모양만. */
public interface Codec<A> extends Encoder<A>, Decoder<A> {

    static <A> Codec<A> unit(java.util.function.Supplier<A> value) { throw new UnsupportedOperationException("dfu stub"); }

    com.mojang.serialization.codecs.PrimitiveCodec<String> STRING = null;

    default <S> Codec<S> comapFlatMap(java.util.function.Function<? super A, ? extends DataResult<? extends S>> to, java.util.function.Function<? super S, ? extends A> from) {
        throw new UnsupportedOperationException("dfu stub");
    }

    /** 실행 때는 진짜 DFU 의 같은 메서드(이름 붙은 칸 하나로 감싼 맵 코덱). */
    default MapCodec<A> fieldOf(String name) { throw new UnsupportedOperationException("dfu stub"); }

    default <S> Codec<S> xmap(java.util.function.Function<? super A, ? extends S> to, java.util.function.Function<? super S, ? extends A> from) {
        throw new UnsupportedOperationException("dfu stub");
    }
}
