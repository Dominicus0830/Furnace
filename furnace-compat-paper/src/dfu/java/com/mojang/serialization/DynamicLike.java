package com.mojang.serialization;

import com.mojang.datafixers.util.Pair;
import java.util.stream.Stream;

/** DataFixerUpper 대역(컴파일 전용 — 시험 클래스패스에서는 이름으로 값을 꺼내는 데까지만 돈다). 진짜 DynamicLike 의 부분집합. */
public abstract class DynamicLike<T> {
    protected final DynamicOps<T> ops;

    public DynamicLike(DynamicOps<T> ops) { this.ops = ops; }

    public DynamicOps<T> getOps() { return ops; }

    public abstract DataResult<Number> asNumber();

    public abstract DataResult<String> asString();

    public abstract DataResult<Boolean> asBoolean();

    public abstract DataResult<Stream<Dynamic<T>>> asStreamOpt();

    public abstract OptionalDynamic<T> get(String key);

    public abstract <A> DataResult<Pair<A, T>> decode(Decoder<? extends A> decoder);

    public <A> DataResult<A> read(Decoder<? extends A> decoder) { return this.<A>decode(decoder).map(Pair::getFirst); }

    public Number asNumber(Number defaultValue) { return asNumber().result().orElse(defaultValue); }

    public int asInt(int defaultValue) { return asNumber(defaultValue).intValue(); }

    public long asLong(long defaultValue) { return asNumber(defaultValue).longValue(); }

    public float asFloat(float defaultValue) { return asNumber(defaultValue).floatValue(); }

    public double asDouble(double defaultValue) { return asNumber(defaultValue).doubleValue(); }

    public String asString(String defaultValue) { return asString().result().orElse(defaultValue); }

    public boolean asBoolean(boolean defaultValue) { return asBoolean().result().orElse(defaultValue); }

    public Stream<Dynamic<T>> asStream() { return asStreamOpt().result().orElseGet(Stream::empty); }
}
