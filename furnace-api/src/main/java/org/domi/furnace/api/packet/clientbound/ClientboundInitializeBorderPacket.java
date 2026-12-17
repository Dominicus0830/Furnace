// 월드 보더 전체 설정(접속·차원 이동 때 보내는 묶음). maxSize 는 보더가 가질 수 있는 최대 크기.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundInitializeBorderPacket(double centerX, double centerZ, double oldSize, double newSize, long lerpTimeMillis, int maxSize, int warningBlocks, int warningSeconds) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundInitializeBorderPacket> type() { return PacketTypes.Clientbound.INITIALIZE_BORDER; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("new_center_x", centerX).with("new_center_z", centerZ).with("old_size", oldSize).with("new_size", newSize).with("lerp_time", lerpTimeMillis).with("new_absolute_max_size", maxSize).with("warning_blocks", warningBlocks).with("warning_time", warningSeconds); }

    public static ClientboundInitializeBorderPacket of(PacketStruct f) { return new ClientboundInitializeBorderPacket((Double) f.get("new_center_x"), (Double) f.get("new_center_z"), (Double) f.get("old_size"), (Double) f.get("new_size"), (Long) f.get("lerp_time"), (Integer) f.get("new_absolute_max_size"), (Integer) f.get("warning_blocks"), (Integer) f.get("warning_time")); }
}
