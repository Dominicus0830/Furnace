package io.papermc.paper.registry.data.util;

import java.util.OptionalInt;

/** Paper Checks: 빌더 인자·설정 검사(예외 종류와 문구가 Paper 와 같다). */
public final class Checks {

    private Checks() {}

    public static <T> T asConfigured(final T value, final String field) {
        if (value == null) throw new IllegalStateException(field + " has not been configured");
        return value;
    }

    public static int asConfigured(final OptionalInt value, final String field) {
        if (value.isEmpty()) throw new IllegalStateException(field + " has not been configured");
        return value.getAsInt();
    }

    public static <T> T asArgument(final T value, final String field) {
        if (value == null) throw new IllegalArgumentException("argument " + field + " cannot be null");
        return value;
    }

    public static int asArgumentRange(final int value, final String field, final int minInclusive, final int maxInclusive) {
        if (value < minInclusive || value > maxInclusive) {
            throw new IllegalArgumentException("argument " + field + " must be [" + minInclusive + ", " + maxInclusive + "]");
        }
        return value;
    }

    public static int asArgumentMin(final int value, final String field, final int minInclusive) {
        if (value < minInclusive) throw new IllegalArgumentException("argument " + field + " must be [" + minInclusive + ",+inf)");
        return value;
    }
}
