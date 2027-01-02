// S→C 엔티티 속도(set_entity_motion): 엔티티 id 와 LpVec3.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.LpVec3;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket")
public record SetEntityMotion(int entityId, double vx, double vy, double vz) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_ENTITY_MOTION;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        LpVec3.write(buf, vx, vy, vz);
    }
}
