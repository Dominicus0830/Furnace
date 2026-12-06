package io.papermc.paper.configuration.type.number;

import java.util.OptionalInt;
import java.util.function.IntPredicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Paper 설정의 "정수 또는 기본값/끔" 값(Paper 1.21.1 {@code IntOr} 몸통 그대로). Furnace 는 Paper 설정 파일을 읽지 않으므로(월드 설정은 Paper 기본값)
 * 설정 직렬화기(configurate {@code SERIALIZER})는 없다.
 */
public interface IntOr {
    Logger LOGGER = LoggerFactory.getLogger(IntOr.class);

    default int or(int fallback) { return value().orElse(fallback); }

    OptionalInt value();

    default boolean isDefined() { return value().isPresent(); }

    default int intValue() { return value().orElseThrow(); }

    /** 값이 없으면 바닐라(부르는 쪽) 기본값을 쓴다. */
    record Default(OptionalInt value) implements IntOr {
        private static final String DEFAULT_VALUE = "default";
        public static final Default USE_DEFAULT = new Default(OptionalInt.empty());
    }

    /** 값이 없으면 그 기능을 끈다. */
    record Disabled(OptionalInt value) implements IntOr {
        private static final String DISABLED_VALUE = "disabled";
        public static final Disabled DISABLED = new Disabled(OptionalInt.empty());

        public boolean test(IntPredicate predicate) { return value.isPresent() && predicate.test(value.getAsInt()); }

        public boolean enabled() { return value.isPresent(); }
    }
}
