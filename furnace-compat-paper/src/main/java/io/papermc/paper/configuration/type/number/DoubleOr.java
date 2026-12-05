package io.papermc.paper.configuration.type.number;

import java.util.OptionalDouble;
import java.util.function.DoublePredicate;

/** Paper 설정의 "실수 또는 기본값/끔" 값(Paper 1.21.1 {@code DoubleOr} 몸통 그대로, 설정 직렬화기 없음 — {@link IntOr} 참고). */
public interface DoubleOr {
    default double or(double fallback) { return value().orElse(fallback); }

    OptionalDouble value();

    default double doubleValue() { return value().orElseThrow(); }

    /** 값이 없으면 바닐라(부르는 쪽) 기본값을 쓴다. */
    record Default(OptionalDouble value) implements DoubleOr {
        private static final String DEFAULT_VALUE = "default";
        public static final Default USE_DEFAULT = new Default(OptionalDouble.empty());
    }

    /** 값이 없으면 그 기능을 끈다. */
    record Disabled(OptionalDouble value) implements DoubleOr {
        private static final String DISABLED_VALUE = "disabled";
        public static final Disabled DISABLED = new Disabled(OptionalDouble.empty());

        public boolean test(DoublePredicate predicate) { return value.isPresent() && predicate.test(value.getAsDouble()); }

        public boolean enabled() { return value.isPresent(); }
    }
}
