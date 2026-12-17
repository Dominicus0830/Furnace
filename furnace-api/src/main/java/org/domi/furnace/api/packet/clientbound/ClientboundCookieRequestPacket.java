// 클라이언트가 저장한 쿠키를 보내 달라는 요청. key 는 "myplugin:session" 같은 이름.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundCookieRequestPacket(String key) implements ClientboundPacket, FieldBacked {

    public ClientboundCookieRequestPacket { Objects.requireNonNull(key, "key"); }

    @Override
    public PacketType<ClientboundCookieRequestPacket> type() { return PacketTypes.Clientbound.COOKIE_REQUEST; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("key", key); }

    public static ClientboundCookieRequestPacket of(PacketStruct f) { return new ClientboundCookieRequestPacket((String) f.get("key")); }
}
