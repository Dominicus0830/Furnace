// S→C 엔티티 절대 위치 맞춤(clientbound entity_position_sync): 델타 범위를 넘거나 오래 안 맞췄을 때. 위치·속도·회전(float)·땅 위.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundEntityPositionSyncPacket")
public record EntityPositionSync(int entityId, double x, double y, double z, double vx, double vy, double vz,
                                 float yaw, float pitch, boolean onGround) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_ENTITY_POSITION_SYNC;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        SyncPlayerPosition.writeChange(buf, x, y, z, vx, vy, vz, yaw, pitch);
        buf.writeBoolean(onGround);
    }
}
