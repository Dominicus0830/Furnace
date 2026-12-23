package com.mojang.serialization;

import com.mojang.datafixers.util.Pair;
import java.util.stream.Stream;

/** DataFixerUpper 대역(컴파일 전용 — 시험 클래스패스에서는 값을 담는 상자로만 돈다). 진짜 Dynamic 과 같은 생성자·getOps·getValue 와 값 꺼내기만 있다. */
public class Dynamic<T> extends DynamicLike<T> {
    private final T value;

    public Dynamic(DynamicOps<T> ops, T value) {
        super(ops);
        this.value = value;
    }

    public T getValue() { return value; }

    /** 그 이름의 값이 있으면 고쳐 담은 새 값, 없으면 그대로인 값. */
    public Dynamic<T> update(String key, java.util.function.Function<Dynamic<?>, Dynamic<?>> function) {
        return new Dynamic<>(ops, ops.update(value, key, v -> function.apply(new Dynamic<>(ops, v)).convert(ops).getValue()));
    }

    public <R> Dynamic<R> convert(DynamicOps<R> outOps) { return new Dynamic<>(outOps, ops.convertTo(outOps, value)); }

    @Override
    public DataResult<Number> asNumber() { return ops.getNumberValue(value); }

    @Override
    public DataResult<String> asString() { return ops.getStringValue(value); }

    @Override
    public DataResult<Boolean> asBoolean() { return ops.getBooleanValue(value); }

    @Override
    public DataResult<Stream<Dynamic<T>>> asStreamOpt() { return ops.getStream(value).map(s -> s.map(e -> new Dynamic<>(ops, e))); }

    @Override
    @SuppressWarnings("unchecked")
    public <A> DataResult<Pair<A, T>> decode(Decoder<? extends A> decoder) { return ((Decoder<A>) decoder).decode(ops, value); }

    @Override
    public OptionalDynamic<T> get(String key) {
        return new OptionalDynamic<>(ops, ops.getMap(value).flatMap(m -> {
            T v = m.get(key);
            return v == null ? DataResult.error(() -> "key missing: " + key) : DataResult.success(new Dynamic<>(ops, v));
        }));
    }
}
