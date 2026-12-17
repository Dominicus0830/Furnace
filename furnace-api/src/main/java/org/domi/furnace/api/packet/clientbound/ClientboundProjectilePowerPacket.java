// 가속 투사체(화염구·돌풍 등)의 가속 세기(바닐라 accelerationPower).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundProjectilePowerPacket(int id, double accelerationPower) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundProjectilePowerPacket> type() { return PacketTypes.Clientbound.PROJECTILE_POWER; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", id).with("acceleration_power", accelerationPower); }

    public static ClientboundProjectilePowerPacket of(PacketStruct f) { return new ClientboundProjectilePowerPacket((Integer) f.get("id"), (Double) f.get("acceleration_power")); }
}
