package com.mojang.serialization;

/** DataFixerUpper 대역(컴파일 전용 — 시험 클래스패스에서는 값을 담는 상자로만 돈다). 진짜 Dynamic 과 같은 생성자·getOps·getValue 만 있다. */
public class Dynamic<T> extends DynamicLike<T> {
    private final T value;

    public Dynamic(DynamicOps<T> ops, T value) {
        super(ops);
        this.value = value;
    }

    public T getValue() { return value; }

    @Override
    public DataResult<String> asString() { return ops.getStringValue(value); }

    @Override
    public OptionalDynamic<T> get(String key) {
        return new OptionalDynamic<>(ops, ops.getMap(value).flatMap(m -> {
            T v = m.get(key);
            return v == null ? DataResult.error(() -> "key missing: " + key) : DataResult.success(new Dynamic<>(ops, v));
        }));
    }
}
