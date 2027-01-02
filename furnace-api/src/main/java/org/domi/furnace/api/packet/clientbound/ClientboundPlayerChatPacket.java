// 서명된 플레이어 채팅 한 줄. globalIndex 는 그 접속에 보낸 서명 채팅의 차례(0부터, 틀리면 클라이언트가 끊는다). signature(256바이트)가 없으면 서명 없는 줄이다. lastSeen 은 서명 캐시 번호(최대 20개, 각 127 까지).
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundPlayerChatPacket(int globalIndex, UUID sender, int index, Optional<byte[]> signature, Body body, Optional<Text> unsignedContent,
        ChatFilterMask filterMask, ChatTypeBound chatType) implements ClientboundPacket, FieldBacked {

    /** content 는 256자까지, timeStamp 는 epoch 밀리초. */
    public record Body(String content, long timeStamp, long salt, List<MessageSignaturePacked> lastSeen) {
        public Body {
            Objects.requireNonNull(content, "content");
            lastSeen = List.copyOf(lastSeen);
        }
    }

    public ClientboundPlayerChatPacket {
        Objects.requireNonNull(sender, "sender");
        Objects.requireNonNull(signature, "signature");
        Objects.requireNonNull(body, "body");
        Objects.requireNonNull(unsignedContent, "unsignedContent");
        Objects.requireNonNull(filterMask, "filterMask");
        Objects.requireNonNull(chatType, "chatType");
        signature = signature.map(byte[]::clone);
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof ClientboundPlayerChatPacket p && globalIndex == p.globalIndex && sender.equals(p.sender) && index == p.index
                && signature.isPresent() == p.signature.isPresent() && (signature.isEmpty() || Arrays.equals(signature.get(), p.signature.get()))
                && body.equals(p.body) && unsignedContent.equals(p.unsignedContent) && filterMask.equals(p.filterMask) && chatType.equals(p.chatType);
    }

    @Override
    public int hashCode() { return Objects.hash(globalIndex, sender, index, signature.map(Arrays::hashCode), body, unsignedContent, filterMask, chatType); }

    @Override
    public PacketType<ClientboundPlayerChatPacket> type() { return PacketTypes.Clientbound.PLAYER_CHAT; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> seen = new ArrayList<>();
        for (MessageSignaturePacked s : body.lastSeen()) seen.add(s.toStruct());
        PacketStruct b = PacketStruct.of().with("content", body.content()).with("time_stamp", body.timeStamp()).with("salt", body.salt()).with("last_seen", seen);
        return PacketStruct.of().with("global_index", globalIndex).with("sender", sender).with("index", index).with("signature", signature).with("body", b)
                .with("unsigned_content", unsignedContent).with("filter_mask", filterMask.toStruct()).with("chat_type", chatType.toStruct());
    }

    @SuppressWarnings("unchecked")
    public static ClientboundPlayerChatPacket of(PacketStruct f) {
        PacketStruct b = (PacketStruct) f.get("body");
        List<MessageSignaturePacked> seen = new ArrayList<>();
        for (Object o : (List<?>) b.get("last_seen")) seen.add(MessageSignaturePacked.of(o));
        return new ClientboundPlayerChatPacket((Integer) f.get("global_index"), (UUID) f.get("sender"), (Integer) f.get("index"), ((Optional<?>) f.get("signature")).map(x -> (byte[]) x),
                new Body((String) b.get("content"), (Long) b.get("time_stamp"), (Long) b.get("salt"), seen), (Optional<Text>) f.get("unsigned_content"),
                ChatFilterMask.of(f.get("filter_mask")), ChatTypeBound.of(f.get("chat_type")));
    }
}
