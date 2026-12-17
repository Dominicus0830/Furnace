// 리소스 팩 내리기. id 가 없으면 보낸 팩을 모두 내린다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundResourcePackPopPacket(Optional<UUID> id) implements ClientboundPacket, FieldBacked {

    public ClientboundResourcePackPopPacket { Objects.requireNonNull(id, "id"); }

    @Override
    public PacketType<ClientboundResourcePackPopPacket> type() { return PacketTypes.Clientbound.RESOURCE_PACK_POP; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", id); }

    public static ClientboundResourcePackPopPacket of(PacketStruct f) { return new ClientboundResourcePackPopPacket(((Optional<?>) f.get("id")).map(o -> (UUID) o)); }
}
