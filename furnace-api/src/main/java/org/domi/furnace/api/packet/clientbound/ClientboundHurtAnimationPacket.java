// 피격 흔들림 애니메이션. yaw 는 맞은 방향(도)이다.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundHurtAnimationPacket(int entityId, float yaw) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundHurtAnimationPacket> type() { return PacketTypes.Clientbound.HURT_ANIMATION; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("id", entityId).with("yaw", yaw); }

    public static ClientboundHurtAnimationPacket of(PacketStruct f) { return new ClientboundHurtAnimationPacket((Integer) f.get("id"), (Float) f.get("yaw")); }
}
