// 경험치 막대 표시. progress 0~1, level, total(점수판용).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetExperiencePacket(float progress, int level, int total) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetExperiencePacket> type() { return PacketTypes.Clientbound.SET_EXPERIENCE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("experience_progress", progress).with("experience_level", level).with("total_experience", total); }

    public static ClientboundSetExperiencePacket of(PacketStruct f) { return new ClientboundSetExperiencePacket((Float) f.get("experience_progress"), (Integer) f.get("experience_level"), (Integer) f.get("total_experience")); }
}
