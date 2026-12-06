package io.papermc.paper.configuration.type.fallback;

import java.util.OptionalInt;

/** Paper 1.21.1 {@code fallback.Util} 몸통 그대로. */
final class Util {
    Util() {}

    /** 음수면 "기본값", 아니면 그 값. */
    static OptionalInt negToDef(int value) { return value < 0 ? OptionalInt.empty() : OptionalInt.of(value); }
}
