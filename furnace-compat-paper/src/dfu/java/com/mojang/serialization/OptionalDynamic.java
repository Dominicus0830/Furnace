package com.mojang.serialization;

/** DataFixerUpper 대역(컴파일 전용). 없을 수도 있는 {@link Dynamic}. */
public final class OptionalDynamic<T> extends DynamicLike<T> {
    private final DataResult<Dynamic<T>> delegate;

    public OptionalDynamic(DynamicOps<T> ops, DataResult<Dynamic<T>> delegate) {
        super(ops);
        this.delegate = delegate;
    }

    public DataResult<Dynamic<T>> get() { return delegate; }

    @Override
    public DataResult<String> asString() { return delegate.flatMap(Dynamic::asString); }

    @Override
    public OptionalDynamic<T> get(String key) { return new OptionalDynamic<>(ops, delegate.flatMap(d -> d.get(key).get())); }
}
