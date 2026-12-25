// S→C 새 광산 수레 움직임(clientbound move_minecart_along_track): 한 틱에 지난 걸음들. 클라이언트가 가중치(지난 거리)대로 보간한다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundMoveMinecartPacket")
public record MoveMinecart(int entityId, List<Step> lerpSteps) implements Packet {

    /** 바닐라 NewMinecartBehavior.MinecartStep. */
    public record Step(Vec3 position, Vec3 movement, float yRot, float xRot, float weight) {}

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_MOVE_MINECART_ALONG_TRACK;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, entityId);
        Types.writeVarInt(buf, lerpSteps.size());
        for (Step s : lerpSteps) {
            write(buf, s.position());
            write(buf, s.movement());
            buf.writeByte(rotationByte(s.yRot()));
            buf.writeByte(rotationByte(s.xRot()));
            buf.writeFloat(s.weight());
        }
    }

    private static void write(ByteBuf buf, Vec3 v) {
        buf.writeDouble(v.x());
        buf.writeDouble(v.y());
        buf.writeDouble(v.z());
    }

    /** ByteBufCodecs.ROTATION_BYTE: Mth.packDegrees. */
    private static int rotationByte(float degrees) {
        float f = degrees * 256.0F / 360.0F;
        int i = (int) f;
        return (byte) (f < i ? i - 1 : i);
    }
}
