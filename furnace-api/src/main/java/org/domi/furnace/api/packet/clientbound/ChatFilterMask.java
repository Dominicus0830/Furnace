// 채팅 글자 거름 표시(바닐라 FilterMask). PARTIALLY_FILTERED 일 때만 mask(거른 글자 자리 비트, 비트셋 long 배열)가 있다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.PacketStruct;

public record ChatFilterMask(Type type, Optional<long[]> mask) {

    /** 와이어 번호 = 서수. */
    public enum Type { PASS_THROUGH, FULLY_FILTERED, PARTIALLY_FILTERED }

    public static final ChatFilterMask PASS_THROUGH = new ChatFilterMask(Type.PASS_THROUGH, Optional.empty());

    public ChatFilterMask {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(mask, "mask");
        if (mask.isPresent() != (type == Type.PARTIALLY_FILTERED)) throw new IllegalArgumentException("mask is only allowed when type is PARTIALLY_FILTERED: " + type);
        mask = mask.map(long[]::clone);
    }

    public static ChatFilterMask partially(long[] mask) { return new ChatFilterMask(Type.PARTIALLY_FILTERED, Optional.of(mask)); }

    @Override
    public boolean equals(Object o) {
        return o instanceof ChatFilterMask f && type == f.type && mask.isPresent() == f.mask.isPresent()
                && (mask.isEmpty() || Arrays.equals(mask.get(), f.mask.get()));
    }

    @Override
    public int hashCode() { return 31 * type.hashCode() + mask.map(Arrays::hashCode).orElse(0); }

    public PacketStruct toStruct() { return PacketStruct.of().with("type", type.name()).with("mask", mask); }

    public static ChatFilterMask of(Object struct) {
        PacketStruct s = (PacketStruct) struct;
        return new ChatFilterMask(Type.valueOf((String) s.get("type")), ((Optional<?>) s.get("mask")).map(m -> (long[]) m));
    }
}
