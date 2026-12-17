// 소리 멈추기. 분류·이름 둘 다 비면 모든 소리, 하나만 있으면 그 조건에 맞는 소리만 멈춘다.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.world.SoundCategory;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundStopSoundPacket(Optional<SoundCategory> source, Optional<String> name) implements ClientboundPacket, FieldBacked {

    public ClientboundStopSoundPacket {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(name, "name");
    }

    @Override
    public PacketType<ClientboundStopSoundPacket> type() { return PacketTypes.Clientbound.STOP_SOUND; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("source", source.map(Enum::name)).with("name", name); }

    public static ClientboundStopSoundPacket of(PacketStruct f) {
        return new ClientboundStopSoundPacket(((Optional<?>) f.get("source")).map(o -> SoundCategory.valueOf((String) o)), ((Optional<?>) f.get("name")).map(o -> (String) o));
    }
}
