// S→C 월드 보더 중심 변경(0x4D): double x, double z (바닐라 ClientboundSetBorderCenterPacket).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.domi.furnace.server.world.WorldBorder;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetBorderCenterPacket")
public record SetBorderCenter(double centerX, double centerZ) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_BORDER_CENTER;

    public static SetBorderCenter of(WorldBorder border) {
        synchronized (border) {
            return new SetBorderCenter(border.clientCenterX(), border.clientCenterZ());
        }
    }

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        buf.writeDouble(centerX);
        buf.writeDouble(centerZ);
    }
}
