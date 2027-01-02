package net.minecraft.nbt;

import java.util.Optional;

/**
 * NBT 값(Mojang 이름 shim). 모양·동작은 1.21.8 Paper 와 같다: 수·문자열은 불변 record, 묶음·리스트·배열은 가변이고, 다른 종류로 읽으면 빈 Optional 이다.
 * {@code toString} 은 SNBT(Furnace {@link org.domi.furnace.api.nbt.Snbt}), 이진 쓰기({@link #write})·읽기({@code TagType.load}, {@link NbtIo})는 바닐라 바이트 꼴이다.
 * Furnace 값과는 {@link NbtBridge} 로 오간다.
 */
public sealed interface Tag permits CompoundTag, CollectionTag, PrimitiveTag, EndTag {
    int OBJECT_HEADER = 8;
    int ARRAY_HEADER = 12;
    int OBJECT_REFERENCE = 4;
    int STRING_SIZE = 28;
    byte TAG_END = 0;
    byte TAG_BYTE = 1;
    byte TAG_SHORT = 2;
    byte TAG_INT = 3;
    byte TAG_LONG = 4;
    byte TAG_FLOAT = 5;
    byte TAG_DOUBLE = 6;
    byte TAG_BYTE_ARRAY = 7;
    byte TAG_STRING = 8;
    byte TAG_LIST = 9;
    byte TAG_COMPOUND = 10;
    byte TAG_INT_ARRAY = 11;
    byte TAG_LONG_ARRAY = 12;
    int MAX_DEPTH = 512;

    byte getId();

    /** 이 태그의 종류(클래스마다의 TYPE). */
    TagType<?> getType();

    /** 바닐라: 이름·번호 없이 몸통만 이진으로 쓴다. */
    default void write(java.io.DataOutput output) throws java.io.IOException { NbtBinary.writePayload(this, output); }

    /** 바닐라: 이 태그가 차지하는 메모리 어림(바이트). */
    int sizeInBytes();

    Tag copy();

    default Optional<String> asString() { return Optional.empty(); }

    default Optional<Number> asNumber() { return Optional.empty(); }

    default Optional<Byte> asByte() { return asNumber().map(Number::byteValue); }

    default Optional<Short> asShort() { return asNumber().map(Number::shortValue); }

    default Optional<Integer> asInt() { return asNumber().map(Number::intValue); }

    default Optional<Long> asLong() { return asNumber().map(Number::longValue); }

    default Optional<Float> asFloat() { return asNumber().map(Number::floatValue); }

    default Optional<Double> asDouble() { return asNumber().map(Number::doubleValue); }

    default Optional<Boolean> asBoolean() { return asByte().map(b -> b != 0); }

    default Optional<byte[]> asByteArray() { return Optional.empty(); }

    default Optional<int[]> asIntArray() { return Optional.empty(); }

    default Optional<long[]> asLongArray() { return Optional.empty(); }

    default Optional<CompoundTag> asCompound() { return Optional.empty(); }

    default Optional<ListTag> asList() { return Optional.empty(); }
}
