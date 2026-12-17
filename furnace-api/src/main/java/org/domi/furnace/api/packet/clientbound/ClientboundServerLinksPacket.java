// 일시 정지 메뉴에 보이는 서버 링크. 항목마다 알려진 종류(known) 이거나 직접 지은 이름(label) 둘 중 하나만 가진다.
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

public record ClientboundServerLinksPacket(List<Link> links) implements ClientboundPacket, FieldBacked {

    /** 바닐라 ServerLinks.KnownLinkType 이름. */
    public enum Known { BUG_REPORT, COMMUNITY_GUIDELINES, SUPPORT, STATUS, FEEDBACK, COMMUNITY, WEBSITE, FORUMS, NEWS, ANNOUNCEMENTS }

    /** 링크 하나. known 과 label 중 정확히 하나만 있어야 한다. */
    public record Link(Known known, Text label, String url) {
        public Link {
            if ((known == null) == (label == null)) throw new IllegalArgumentException("exactly one of known and label is required");
            Objects.requireNonNull(url, "url");
        }
    }

    public ClientboundServerLinksPacket { links = List.copyOf(Objects.requireNonNull(links, "links")); }

    @Override
    public PacketType<ClientboundServerLinksPacket> type() { return PacketTypes.Clientbound.SERVER_LINKS; }

    @Override
    public PacketStruct fields() {
        List<PacketStruct> l = new ArrayList<>();
        for (Link k : links) {
            var m = new LinkedHashMap<String, Object>();
            m.put("known_type", Optional.ofNullable(k.known()).map(Enum::name));
            m.put("label", Optional.ofNullable(k.label()));
            m.put("url", k.url());
            l.add(PacketStruct.of(m));
        }
        return PacketStruct.of().with("links", l);
    }

    public static ClientboundServerLinksPacket of(PacketStruct f) {
        List<Link> l = new ArrayList<>();
        for (Object o : (List<?>) f.get("links")) {
            PacketStruct s = (PacketStruct) o;
            l.add(new Link(((Optional<?>) s.get("known_type")).map(n -> Known.valueOf((String) n)).orElse(null),
                    ((Optional<?>) s.get("label")).map(t -> (Text) t).orElse(null), (String) s.get("url")));
        }
        return new ClientboundServerLinksPacket(l);
    }
}
