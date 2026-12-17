// 채팅 종류와 그 줄에 쓸 이름(바닐라 ChatType.Bound). chatType 은 chat_type 레지스트리 이름("minecraft:say_command"), targetName 은 귓속말 같은 대상 이름.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.text.Text;

public record ChatTypeBound(String chatType, Text name, Optional<Text> targetName) {

    public ChatTypeBound {
        Objects.requireNonNull(chatType, "chatType");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(targetName, "targetName");
    }

    public ChatTypeBound(String chatType, Text name) { this(chatType, name, Optional.empty()); }

    public PacketStruct toStruct() { return PacketStruct.of().with("chat_type", chatType).with("name", name).with("target_name", targetName); }

    @SuppressWarnings("unchecked")
    public static ChatTypeBound of(Object struct) {
        PacketStruct s = (PacketStruct) struct;
        return new ChatTypeBound((String) s.get("chat_type"), (Text) s.get("name"), (Optional<Text>) s.get("target_name"));
    }
}
