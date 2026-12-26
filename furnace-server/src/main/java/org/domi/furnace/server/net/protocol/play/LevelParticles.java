// S→C 입자(level_particles): VarInt 입자 종류, Boolean 장거리, double×3 위치, float×3 퍼짐, float 최대속도, Int 개수, 종류별 옵션.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket")
public record LevelParticles(boolean overrideLimiter, double x, double y, double z, float xDist, float yDist, float zDist,
        float maxSpeed, int count, ParticleOptions particle) implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_LEVEL_PARTICLES;

    @Override
    public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        Types.writeVarInt(buf, ParticleOptions.Registry.id(particle.type()));   // 1.20.1: 종류가 맨 앞, 옵션이 맨 끝
        buf.writeBoolean(overrideLimiter);
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(xDist);
        buf.writeFloat(yDist);
        buf.writeFloat(zDist);
        buf.writeFloat(maxSpeed);
        buf.writeInt(count);
        particle.writeData(buf);
    }
}
