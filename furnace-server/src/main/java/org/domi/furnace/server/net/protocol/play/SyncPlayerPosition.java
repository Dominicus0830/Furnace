// S→C 플레이어 위치 동기화. 클라는 같은 teleportId로 Confirm Teleportation을 보내야 한다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket")
public record SyncPlayerPosition(double x, double y, double z, double vx, double vy, double vz, float yaw, float pitch, int flags, int teleportId)
        implements Packet {

    /** Relative 아홉 축(X·Y·Z·Y_ROT·X_ROT·DELTA_X·DELTA_Y·DELTA_Z·ROTATE_DELTA) 모두 상대값. */
    public static final int RELATIVE_ALL = 0x1FF;

    /** 속도 0. */
    public SyncPlayerPosition(double x, double y, double z, float yaw, float pitch, int flags, int teleportId) {
        this(x, y, z, 0.0, 0.0, 0.0, yaw, pitch, flags, teleportId);
    }

    /** 모두 절대값. */
    public SyncPlayerPosition(double x, double y, double z, float yaw, float pitch, int teleportId) {
        this(x, y, z, yaw, pitch, 0, teleportId);
    }

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_PLAYER_POSITION;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, teleportId);
        writeChange(buf, x, y, z, vx, vy, vz, yaw, pitch);
        buf.writeInt(flags);        // Relative 비트(0 = 모두 절대값)
    }

    /** PositionMoveRotation 와이어: 위치·속도(f64 셋씩)·회전(f32 둘). */
    static void writeChange(ByteBuf buf, double x, double y, double z, double vx, double vy, double vz, float yaw, float pitch) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeDouble(vx);
        buf.writeDouble(vy);
        buf.writeDouble(vz);
        buf.writeFloat(yaw);
        buf.writeFloat(pitch);
    }
}
