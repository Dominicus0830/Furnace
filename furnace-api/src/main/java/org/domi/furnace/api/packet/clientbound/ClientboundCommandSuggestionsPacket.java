// 명령·채팅 자동완성 응답. 클라이언트가 보낸 요청 번호(id), 바꿀 글자 범위(start, length), 후보 목록.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundCommandSuggestionsPacket(int id, int start, int length, List<Suggestion> suggestions) implements ClientboundPacket, FieldBacked {

    /** 후보 하나. tooltip 이 비면 설명이 없다. */
    public record Suggestion(String text, Optional<Text> tooltip) {
        public Suggestion {
            Objects.requireNonNull(text, "text");
            Objects.requireNonNull(tooltip, "tooltip");
        }

        public Suggestion(String text) { this(text, Optional.empty()); }
    }

    public ClientboundCommandSuggestionsPacket { suggestions = List.copyOf(Objects.requireNonNull(suggestions, "suggestions")); }

    @Override
    public PacketType<ClientboundCommandSuggestionsPacket> type() { return PacketTypes.Clientbound.COMMAND_SUGGESTIONS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Suggestion s : suggestions) {
            var m = new LinkedHashMap<String, Object>();
            m.put("text", s.text());
            m.put("tooltip", s.tooltip());
            l.add(PacketStruct.of(m));
        }
        return PacketStruct.of().with("id", id).with("start", start).with("length", length).with("suggestions", l);
    }

    public static ClientboundCommandSuggestionsPacket of(PacketStruct f) {
        List<Suggestion> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("suggestions")) {
            PacketStruct s = (PacketStruct) o;
            l.add(new Suggestion((String) s.get("text"), ((Optional<?>) s.get("tooltip")).map(t -> (Text) t)));
        }
        return new ClientboundCommandSuggestionsPacket((Integer) f.get("id"), (Integer) f.get("start"), (Integer) f.get("length"), l);
    }
}
