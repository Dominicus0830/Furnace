// 폭발(clientbound explode): 위치·반경·부서진 칸(정수 좌표 기준 상대 바이트)·플레이어 밀림. 소리와 입자는 클라이언트가 정한다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundExplodePacket")
public record ExplodePacket(double x, double y, double z, float power, List<Pos> toBlow, float kx, float ky, float kz) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_EXPLODE;
    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(power);
        int fx = (int) Math.floor(x), fy = (int) Math.floor(y), fz = (int) Math.floor(z);
        Types.writeVarInt(buf, toBlow.size());
        for (Pos p : toBlow) {
            buf.writeByte(p.x() - fx);
            buf.writeByte(p.y() - fy);
            buf.writeByte(p.z() - fz);
        }
        buf.writeFloat(kx);
        buf.writeFloat(ky);
        buf.writeFloat(kz);
    }
}
