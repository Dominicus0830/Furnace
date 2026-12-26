// 명령 입력. 앞의 '/' 는 없다.
// 1.20.1 은 서명할 인자가 있는 명령(/msg 등)도 이 패킷 하나로 온다. 그때 argumentSignatures 에 인자마다 서명이 들어 있다.
// command 를 바꾸면 인자 서명이 맞지 않는다. 바꿀 때는 withCommand 로 서명을 함께 지운다.
//
// lastSeenOffset 과 lastSeenAcknowledged(20비트)는 클라이언트가 확인한 메시지 목록이다. 그대로 둔다.
package org.domi.furnace.api.packet.serverbound;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.ServerboundPacket;

public record ServerboundChatCommandPacket(String command, Instant timestamp, long salt, List<ArgumentSignature> argumentSignatures, int lastSeenOffset,
                                           int lastSeenAcknowledged) implements ServerboundPacket {

    /** 인자 하나의 서명. name 은 16자까지, signature 는 256바이트다. */
    public record ArgumentSignature(String name, byte[] signature) {
        public ArgumentSignature {
            Objects.requireNonNull(name, "name");
            if (name.length() > 16) throw new IllegalArgumentException("the argument name can be at most 16 characters: " + name.length());
            if (signature.length != 256) throw new IllegalArgumentException("the signature must be 256 bytes: " + signature.length);
            signature = signature.clone();
        }

        @Override
        public byte[] signature() { return signature.clone(); }

        @Override
        public boolean equals(Object o) { return o instanceof ArgumentSignature a && name.equals(a.name) && Arrays.equals(signature, a.signature); }

        @Override
        public int hashCode() { return 31 * name.hashCode() + Arrays.hashCode(signature); }
    }

    public ServerboundChatCommandPacket {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(timestamp, "timestamp");
        argumentSignatures = List.copyOf(argumentSignatures);
        if (argumentSignatures.size() > 8) throw new IllegalArgumentException("at most 8 argument signatures: " + argumentSignatures.size());
    }

    /** 서명 없는 명령. */
    public ServerboundChatCommandPacket(String command) { this(command, Instant.now(), 0L, List.of(), 0, 0); }

    /** 명령 글을 바꾸고 인자 서명을 지운다. */
    public ServerboundChatCommandPacket withCommand(String command) {
        return new ServerboundChatCommandPacket(command, timestamp, salt, List.of(), lastSeenOffset, lastSeenAcknowledged);
    }

    @Override
    public PacketType<ServerboundChatCommandPacket> type() { return PacketTypes.Serverbound.CHAT_COMMAND; }
}
