// 채팅 입력칸 자동완성 후보에 이름을 더하거나(ADD) 빼거나(REMOVE) 통째로 바꾼다(SET).
package org.domi.furnace.api.packet.clientbound;

import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundCustomChatCompletionsPacket(Action action, List<String> entries) implements ClientboundPacket, FieldBacked {

    /** 와이어 번호 = 서수(바닐라 Action 상수 순서). */
    public enum Action { ADD, REMOVE, SET }

    public ClientboundCustomChatCompletionsPacket {
        Objects.requireNonNull(action, "action");
        entries = List.copyOf(entries);
    }

    @Override
    public PacketType<ClientboundCustomChatCompletionsPacket> type() { return PacketTypes.Clientbound.CUSTOM_CHAT_COMPLETIONS; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("action", action.name()).with("entries", entries); }

    @SuppressWarnings("unchecked")
    public static ClientboundCustomChatCompletionsPacket of(PacketStruct f) {
        return new ClientboundCustomChatCompletionsPacket(Action.valueOf((String) f.get("action")), (List<String>) f.get("entries"));
    }
}
