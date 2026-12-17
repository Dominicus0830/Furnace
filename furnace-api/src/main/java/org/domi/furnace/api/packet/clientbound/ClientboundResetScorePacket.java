// 점수 지우기. objectiveName 이 비면 owner 의 모든 목표 점수를 지운다(바닐라 null).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundResetScorePacket(String owner, Optional<String> objectiveName) implements ClientboundPacket, FieldBacked {

    public ClientboundResetScorePacket { Objects.requireNonNull(objectiveName, "objectiveName"); }

    @Override
    public PacketType<ClientboundResetScorePacket> type() { return PacketTypes.Clientbound.RESET_SCORE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("owner", owner).with("objective_name", objectiveName); }

    @SuppressWarnings("unchecked")
    public static ClientboundResetScorePacket of(PacketStruct f) {
        return new ClientboundResetScorePacket((String) f.get("owner"), (Optional<String>) f.get("objective_name"));
    }
}
