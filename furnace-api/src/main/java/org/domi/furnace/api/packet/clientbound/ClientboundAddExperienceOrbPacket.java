// 경험치 구슬 생성. value 는 구슬 하나의 경험치(와이어 i16).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundAddExperienceOrbPacket(int id, double x, double y, double z, int value) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundAddExperienceOrbPacket> type() { return PacketTypes.Clientbound.ADD_EXPERIENCE_ORB; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", id).with("x", x).with("y", y).with("z", z).with("value", value); }

    public static ClientboundAddExperienceOrbPacket of(PacketStruct f) { return new ClientboundAddExperienceOrbPacket((Integer) f.get("id"), (Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"), (Integer) f.get("value")); }
}
