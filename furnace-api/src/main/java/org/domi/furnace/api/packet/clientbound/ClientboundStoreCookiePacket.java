// 클라이언트에 쿠키를 저장시킨다(payload 최대 5120바이트는 바닐라 클라이언트가 검사).
package org.domi.furnace.api.packet.clientbound;

import java.util.Arrays;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundStoreCookiePacket(String key, byte[] payload) implements ClientboundPacket, FieldBacked {

    public ClientboundStoreCookiePacket {
        Objects.requireNonNull(key, "key");
        payload = Objects.requireNonNull(payload, "payload").clone();
    }

    @Override
    public byte[] payload() { return payload.clone(); }

    @Override
    public boolean equals(Object o) { return o instanceof ClientboundStoreCookiePacket p && key.equals(p.key) && Arrays.equals(payload, p.payload); }

    @Override
    public int hashCode() { return 31 * key.hashCode() + Arrays.hashCode(payload); }

    @Override
    public String toString() { return "ClientboundStoreCookiePacket[key=" + key + ", payload=" + payload.length + " bytes]"; }

    @Override
    public PacketType<ClientboundStoreCookiePacket> type() { return PacketTypes.Clientbound.STORE_COOKIE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("key", key).with("payload", payload); }

    public static ClientboundStoreCookiePacket of(PacketStruct f) { return new ClientboundStoreCookiePacket((String) f.get("key"), (byte[]) f.get("payload")); }
}
