// S→C 다른 플레이어 스폰(add_player). 머리 방향은 뒤따르는 SetHeadRotation 이 알린다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundAddPlayerPacket")
public record AddPlayer(int entityId, UUID uuid, double x, double y, double z, float yaw, float pitch) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_ADD_PLAYER;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        Types.writeUuid(buf, uuid);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        Types.writeAngle(buf, yaw);
        Types.writeAngle(buf, pitch);
    }
}
