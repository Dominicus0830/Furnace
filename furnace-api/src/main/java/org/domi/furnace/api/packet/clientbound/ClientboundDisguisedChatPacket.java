// 보낸 사람 서명이 없는 채팅 한 줄(명령으로 보낸 말·서버가 만든 말). 어떻게 보일지는 chatType 이 정한다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundDisguisedChatPacket(Text message, ChatTypeBound chatType) implements ClientboundPacket, FieldBacked {

    public ClientboundDisguisedChatPacket {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(chatType, "chatType");
    }

    @Override
    public PacketType<ClientboundDisguisedChatPacket> type() { return PacketTypes.Clientbound.DISGUISED_CHAT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("message", message).with("chat_type", chatType.toStruct()); }

    public static ClientboundDisguisedChatPacket of(PacketStruct f) { return new ClientboundDisguisedChatPacket((Text) f.get("message"), ChatTypeBound.of(f.get("chat_type"))); }
}
