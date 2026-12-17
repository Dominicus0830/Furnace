// 이 플레이어의 체력·허기·포화도 표시.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetHealthPacket(float health, int food, float saturation) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetHealthPacket> type() { return PacketTypes.Clientbound.SET_HEALTH; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("health", health).with("food", food).with("saturation", saturation); }

    public static ClientboundSetHealthPacket of(PacketStruct f) {
        return new ClientboundSetHealthPacket((Float) f.get("health"), (Integer) f.get("food"), (Float) f.get("saturation"));
    }
}
