// 명령 트리(클라이언트가 자동완성·색칠에 쓴다). 노드 목록과 루트 번호. 순환·범위 밖 번호 같은 틀린 트리는 보낼 때 코덱이 거절한다.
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

public record ClientboundCommandsPacket(List<Node> entries, int rootIndex) implements ClientboundPacket, FieldBacked {

    /** 와이어 번호 = 서수. */
    public enum NodeType { ROOT, LITERAL, ARGUMENT }

    /**
     * 노드 하나. children·redirect 는 entries 안의 번호. argumentType 은 {parser: 이름, …매개변수} 모양(ARGUMENT 만),
     * suggestionId 는 서버가 후보를 주는 인자의 후보 종류 이름(ARGUMENT 만).
     * restricted 는 권한이 필요한 명령(클라이언트가 실행 전에 확인 창을 띄운다).
     */
    public record Node(NodeType type, boolean executable, boolean restricted, List<Integer> children, Optional<Integer> redirect, Optional<String> name,
                       Optional<PacketStruct> argumentType, Optional<String> suggestionId) {
        public Node {
            Objects.requireNonNull(type, "type");
            children = List.copyOf(children);
            Objects.requireNonNull(redirect, "redirect");
            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(argumentType, "argumentType");
            Objects.requireNonNull(suggestionId, "suggestionId");
        }
    }

    public ClientboundCommandsPacket { entries = List.copyOf(Objects.requireNonNull(entries, "entries")); }

    @Override
    public PacketType<ClientboundCommandsPacket> type() { return PacketTypes.Clientbound.COMMANDS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Node n : entries) {
            var m = new LinkedHashMap<String, Object>();
            m.put("type", n.type().name());
            m.put("executable", n.executable());
            m.put("restricted", n.restricted());
            m.put("children", n.children().stream().mapToInt(Integer::intValue).toArray());
            m.put("redirect", n.redirect());
            m.put("name", n.name());
            m.put("argument_type", n.argumentType());
            m.put("suggestion_id", n.suggestionId());
            l.add(PacketStruct.of(m));
        }
        return PacketStruct.of().with("entries", l).with("root_index", rootIndex);
    }

    @SuppressWarnings("unchecked")
    public static ClientboundCommandsPacket of(PacketStruct f) {
        List<Node> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("entries")) {
            PacketStruct s = (PacketStruct) o;
            List<Integer> ch = new ArrayList<>();
            for (int c : (int[]) s.get("children")) ch.add(c);
            l.add(new Node(NodeType.valueOf((String) s.get("type")), (Boolean) s.get("executable"), (Boolean) s.get("restricted"), ch, (Optional<Integer>) s.get("redirect"),
                    (Optional<String>) s.get("name"), (Optional<PacketStruct>) s.get("argument_type"), (Optional<String>) s.get("suggestion_id")));
        }
        return new ClientboundCommandsPacket(l, (Integer) f.get("root_index"));
    }
}
