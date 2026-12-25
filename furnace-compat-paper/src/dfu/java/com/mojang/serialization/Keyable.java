package com.mojang.serialization;

import java.util.stream.Stream;

/** DataFixerUpper 대역(컴파일·시험 전용). */
public interface Keyable {

    <T> Stream<T> keys(DynamicOps<T> ops);
}
