// 서버 목록에 보이는 정보(채팅 신고용 motd 와 아이콘 PNG). iconBytes 가 null 이면 아이콘 없음. enforcesSecureChat 은 보안 채팅 강제 여부.
package org.domi.furnace.api.packet.clientbound;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundServerDataPacket(Text motd, byte[] iconBytes, boolean enforcesSecureChat) implements ClientboundPacket, FieldBacked {

    public ClientboundServerDataPacket {
        Objects.requireNonNull(motd, "motd");
        iconBytes = iconBytes == null ? null : iconBytes.clone();
    }

    @Override
    public byte[] iconBytes() { return iconBytes == null ? null : iconBytes.clone(); }

    @Override
    public boolean equals(Object o) { return o instanceof ClientboundServerDataPacket p && motd.equals(p.motd) && Arrays.equals(iconBytes, p.iconBytes)
            && enforcesSecureChat == p.enforcesSecureChat; }

    @Override
    public int hashCode() { return 31 * (31 * motd.hashCode() + Arrays.hashCode(iconBytes)) + Boolean.hashCode(enforcesSecureChat); }

    @Override
    public String toString() { return "ClientboundServerDataPacket[motd=" + motd + ", icon=" + (iconBytes == null ? "none" : iconBytes.length + " bytes") + ", enforcesSecureChat=" + enforcesSecureChat + "]"; }

    @Override
    public PacketType<ClientboundServerDataPacket> type() { return PacketTypes.Clientbound.SERVER_DATA; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("motd", motd).with("icon_bytes", Optional.ofNullable(iconBytes)).with("enforces_secure_chat", enforcesSecureChat); }

    public static ClientboundServerDataPacket of(PacketStruct f) { return new ClientboundServerDataPacket((Text) f.get("motd"), (byte[]) ((Optional<?>) f.get("icon_bytes")).orElse(null), (Boolean) f.get("enforces_secure_chat")); }
}
