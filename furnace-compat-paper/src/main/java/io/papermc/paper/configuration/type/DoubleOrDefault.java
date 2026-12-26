package io.papermc.paper.configuration.type;

import java.util.OptionalDouble;

/** Paper 설정의 "실수 또는 기본값" 값(Paper {@code DoubleOrDefault} 몸통 그대로, 설정 직렬화기 없음 — {@link IntOr} 참고). */
public final class DoubleOrDefault {

    private static final String DEFAULT_VALUE = "default";
    public static final DoubleOrDefault USE_DEFAULT = new DoubleOrDefault(OptionalDouble.empty());
    private OptionalDouble value;

    public DoubleOrDefault(OptionalDouble value) { this.value = value; }

    public OptionalDouble value() { return value; }

    public void value(OptionalDouble value) { this.value = value; }

    /** 값이 없으면 부르는 쪽 기본값. */
    public double or(double fallback) { return value.orElse(fallback); }
}
