// S→C 월드 기본 스폰(LevelData.RespawnData): 차원, 블록 자리(나침반 기준점), yaw, pitch
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundSetDefaultSpawnPositionPacket")
public record SetDefaultSpawnPosition(String dimension, int x, int y, int z, float yaw, float pitch) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_SET_DEFAULT_SPAWN_POSITION;

    @Override
    public int id() {
        return ID;
    }

    @Override
    public void write(ByteBuf buf) {
        Types.writeString(buf, dimension);
        Types.writeBlockPos(buf, x, y, z);
        buf.writeFloat(yaw);
        buf.writeFloat(pitch);
    }
}
