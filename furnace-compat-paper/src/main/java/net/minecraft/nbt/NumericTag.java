package net.minecraft.nbt;

import java.util.Optional;

/** 수 태그의 공통 모양. 다른 종류로 읽으면 바닐라와 같은 변환(실수는 내림, 좁히기는 잘림)이다. */
public sealed interface NumericTag extends PrimitiveTag permits ByteTag, ShortTag, IntTag, LongTag, FloatTag, DoubleTag {
    byte byteValue();

    short shortValue();

    int intValue();

    long longValue();

    float floatValue();

    double doubleValue();

    Number box();

    @Override
    default Optional<Number> asNumber() { return Optional.of(box()); }

    @Override
    default Optional<Byte> asByte() { return Optional.of(byteValue()); }

    @Override
    default Optional<Short> asShort() { return Optional.of(shortValue()); }

    @Override
    default Optional<Integer> asInt() { return Optional.of(intValue()); }

    @Override
    default Optional<Long> asLong() { return Optional.of(longValue()); }

    @Override
    default Optional<Float> asFloat() { return Optional.of(floatValue()); }

    @Override
    default Optional<Double> asDouble() { return Optional.of(doubleValue()); }

    @Override
    default Optional<Boolean> asBoolean() { return Optional.of(byteValue() != 0); }
}
