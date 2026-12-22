package com.mojang.serialization;

/** DataFixerUpper 대역(컴파일 전용 — 시험 클래스패스에서는 이름으로 값을 꺼내는 데까지만 돈다). 진짜 DynamicLike 의 부분집합. */
public abstract class DynamicLike<T> {
    protected final DynamicOps<T> ops;

    public DynamicLike(DynamicOps<T> ops) { this.ops = ops; }

    public DynamicOps<T> getOps() { return ops; }

    public abstract DataResult<String> asString();

    public abstract OptionalDynamic<T> get(String key);
}
