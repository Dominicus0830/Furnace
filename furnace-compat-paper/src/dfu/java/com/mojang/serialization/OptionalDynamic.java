package com.mojang.serialization;

import com.mojang.datafixers.util.Pair;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;

/** DataFixerUpper 대역(컴파일 전용). 없을 수도 있는 {@link Dynamic}. */
public final class OptionalDynamic<T> extends DynamicLike<T> {
    private final DataResult<Dynamic<T>> delegate;

    public OptionalDynamic(DynamicOps<T> ops, DataResult<Dynamic<T>> delegate) {
        super(ops);
        this.delegate = delegate;
    }

    public DataResult<Dynamic<T>> get() { return delegate; }

    public Optional<Dynamic<T>> result() { return delegate.result(); }

    public <U> DataResult<U> flatMap(Function<? super Dynamic<T>, ? extends DataResult<U>> mapper) { return delegate.flatMap(mapper); }

    @Override
    public DataResult<Number> asNumber() { return flatMap(DynamicLike::asNumber); }

    @Override
    public DataResult<String> asString() { return flatMap(DynamicLike::asString); }

    @Override
    public DataResult<Boolean> asBoolean() { return flatMap(DynamicLike::asBoolean); }

    @Override
    public DataResult<Stream<Dynamic<T>>> asStreamOpt() { return flatMap(DynamicLike::asStreamOpt); }

    @Override
    public OptionalDynamic<T> get(String key) { return new OptionalDynamic<>(ops, delegate.flatMap(d -> d.get(key).get())); }

    @Override
    public <A> DataResult<Pair<A, T>> decode(Decoder<? extends A> decoder) { return flatMap(d -> d.<A>decode(decoder)); }

    public Dynamic<T> orElseEmptyMap() { return result().orElseGet(() -> new Dynamic<>(ops, ops.emptyMap())); }

    public Dynamic<T> orElseEmptyList() { return result().orElseGet(() -> new Dynamic<>(ops, ops.emptyList())); }
}
