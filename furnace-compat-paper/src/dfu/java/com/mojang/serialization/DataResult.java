package com.mojang.serialization;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * DataFixerUpper 6.0.8 대역(컴파일·시험 전용). 진짜처럼 클래스이고 오류 쪽은 {@link PartialResult} 라 같은 바이트코드로 링크된다.
 * 호환 계층이 쓰는 멤버만, 오류 결과는 문구와 (있으면) 일부 값을 쥔다.
 */
public class DataResult<R> {

    private final R value;
    private final PartialResult<R> error;

    private DataResult(R value, PartialResult<R> error) {
        this.value = value;
        this.error = error;
    }

    public static <R> DataResult<R> success(R result) { return new DataResult<>(result, null); }

    public static <R> DataResult<R> error(Supplier<String> message) { return new DataResult<>(null, new PartialResult<>(message, Optional.empty())); }

    public static <R> DataResult<R> error(Supplier<String> message, R partial) { return new DataResult<>(null, new PartialResult<>(message, Optional.of(partial))); }

    /** 성공했을 때의 값(오류 결과는 빈 값 — 일부 값이 있어도 비어 있다). */
    public Optional<R> result() { return error == null ? Optional.of(value) : Optional.empty(); }

    /** 오류 결과(성공이면 빈 값). */
    public Optional<PartialResult<R>> error() { return Optional.ofNullable(error); }

    /** 오류면 문구를 넘기고 일부 값을 준다. */
    public Optional<R> resultOrPartial(Consumer<String> onError) {
        if (error == null) return Optional.of(value);
        onError.accept(error.message());
        return error.partial;
    }

    /** 오류면 문구를 넘기고, 일부 값을 받아 주면(allowPartial) 그것을, 아니면 던진다. */
    public R getOrThrow(boolean allowPartial, Consumer<String> onError) {
        if (error == null) return value;
        onError.accept(error.message());
        if (allowPartial && error.partial.isPresent()) return error.partial.get();
        throw new RuntimeException(error.message());
    }

    public <T> DataResult<T> map(Function<? super R, ? extends T> function) {
        return error == null ? success(function.apply(value)) : new DataResult<>(null, new PartialResult<>(error.message, error.partial.map(function)));
    }

    public <R2> DataResult<R2> flatMap(Function<? super R, ? extends DataResult<R2>> function) {
        return error == null ? function.apply(value) : error(error.message);
    }

    public DataResult<R> mapError(UnaryOperator<String> function) {
        return error == null ? this : new DataResult<>(null, new PartialResult<>(() -> function.apply(error.message()), error.partial));
    }

    @Override
    public String toString() { return "DataResult[" + (error == null ? value : error) + "]"; }

    /** 오류 문구와 일부 값. */
    public static class PartialResult<R> {
        private final Supplier<String> message;
        private final Optional<R> partial;

        public PartialResult(Supplier<String> message, Optional<R> partial) {
            this.message = message;
            this.partial = partial;
        }

        public String message() { return message.get(); }

        @Override
        public String toString() { return "DynamicException[" + message() + " " + partial + "]"; }
    }
}
