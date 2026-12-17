// 월드 보더 경고 시간(초).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetBorderWarningDelayPacket(int warningSeconds) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetBorderWarningDelayPacket> type() { return PacketTypes.Clientbound.SET_BORDER_WARNING_DELAY; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("warning_delay", warningSeconds); }

    public static ClientboundSetBorderWarningDelayPacket of(PacketStruct f) { return new ClientboundSetBorderWarningDelayPacket((Integer) f.get("warning_delay")); }
}
