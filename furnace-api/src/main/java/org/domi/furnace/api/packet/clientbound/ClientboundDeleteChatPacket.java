// 이미 보낸 서명 채팅 한 줄 지우기(클라이언트가 그 줄을 "삭제됨" 표시로 바꾼다). 서명 캐시 번호는 127 까지다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundDeleteChatPacket(MessageSignaturePacked messageSignature) implements ClientboundPacket, FieldBacked {

    public ClientboundDeleteChatPacket { Objects.requireNonNull(messageSignature, "messageSignature"); }

    @Override
    public PacketType<ClientboundDeleteChatPacket> type() { return PacketTypes.Clientbound.DELETE_CHAT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("message_signature", messageSignature.toStruct()); }

    public static ClientboundDeleteChatPacket of(PacketStruct f) { return new ClientboundDeleteChatPacket(MessageSignaturePacked.of(f.get("message_signature"))); }
}
