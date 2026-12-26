// 탄 것의 위치·방향을 서버 값으로 되돌린다(클라이언트가 움직인 탈것을 서버가 고칠 때).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundMoveVehiclePacket(double x, double y, double z, float yRot, float xRot) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundMoveVehiclePacket> type() { return PacketTypes.Clientbound.MOVE_VEHICLE; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("position", PacketStruct.of().with("x", x).with("y", y).with("z", z)).with("y_rot", yRot).with("x_rot", xRot); }

    public static ClientboundMoveVehiclePacket of(PacketStruct f) {
        PacketStruct at = (PacketStruct) f.get("position");
        return new ClientboundMoveVehiclePacket((Double) at.get("x"), (Double) at.get("y"), (Double) at.get("z"), (Float) f.get("y_rot"), (Float) f.get("x_rot"));
    }
}
