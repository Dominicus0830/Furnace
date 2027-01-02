// S→C waypoint — 위치 표시 막대의 점 하나를 더하고(0)·지우고(1)·고친다(2). 식별자는 늘 UUID(Either 왼쪽).
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.UUID;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort({"net.minecraft.network.protocol.game.ClientboundTrackedWaypointPacket", "net.minecraft.world.waypoints.TrackedWaypoint"})
public record TrackedWaypointPacket(int operation, UUID uuid, String style, Integer color, int type, int x, int y, int z, float angle)
        implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_WAYPOINT;
    public static final int TRACK = 0, UNTRACK = 1, UPDATE = 2;
    public static final int EMPTY = 0, POSITION = 1, CHUNK = 2, AZIMUTH = 3;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, operation);
        buf.writeBoolean(true);
        Types.writeUuid(buf, uuid);
        Types.writeString(buf, style);
        buf.writeBoolean(color != null);
        if (color != null) {
            buf.writeByte(color >> 16);
            buf.writeByte(color >> 8);
            buf.writeByte(color);
        }
        Types.writeVarInt(buf, type);
        switch (type) {
            case POSITION -> {
                Types.writeVarInt(buf, x);
                Types.writeVarInt(buf, y);
                Types.writeVarInt(buf, z);
            }
            case CHUNK -> {
                Types.writeVarInt(buf, x);
                Types.writeVarInt(buf, z);
            }
            case AZIMUTH -> buf.writeFloat(angle);
            default -> { }
        }
    }
}
