// 채팅 서명 한 개의 압축형(바닐라 MessageSignature.Packed). id 는 클라이언트 서명 캐시 칸 번호(0~127)이고, -1 이면 256바이트 서명 전체를 함께 보낸다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.PacketStruct;

public record MessageSignaturePacked(int id, Optional<byte[]> fullSignature) {

    public MessageSignaturePacked {
        Objects.requireNonNull(fullSignature, "fullSignature");
        if (id < -1) throw new IllegalArgumentException("id must be at least -1 (full signature): " + id);
        if ((id == -1) != fullSignature.isPresent()) throw new IllegalArgumentException("fullSignature must be present exactly when id is -1: " + id);
        fullSignature = fullSignature.map(byte[]::clone);
    }

    public static MessageSignaturePacked cached(int id) { return new MessageSignaturePacked(id, Optional.empty()); }

    public static MessageSignaturePacked full(byte[] signature) { return new MessageSignaturePacked(-1, Optional.of(signature)); }

    @Override
    public boolean equals(Object o) {
        return o instanceof MessageSignaturePacked m && id == m.id
                && fullSignature.isPresent() == m.fullSignature.isPresent()
                && (fullSignature.isEmpty() || Arrays.equals(fullSignature.get(), m.fullSignature.get()));
    }

    @Override
    public int hashCode() { return 31 * id + fullSignature.map(Arrays::hashCode).orElse(0); }

    public PacketStruct toStruct() { return PacketStruct.of().with("id", id).with("full_signature", fullSignature); }

    public static MessageSignaturePacked of(Object struct) {
        PacketStruct s = (PacketStruct) struct;
        return new MessageSignaturePacked((Integer) s.get("id"), ((Optional<?>) s.get("full_signature")).map(b -> (byte[]) b));
    }
}
