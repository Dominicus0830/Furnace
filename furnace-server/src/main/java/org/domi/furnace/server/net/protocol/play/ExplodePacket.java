// 폭발(clientbound explode): 위치·반경·부서진 칸(정수 좌표 기준 상대 바이트)·플레이어 밀림·블록 상호작용·입자 두 개(옵션 포함)·소리 홀더.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

@VanillaPort("net.minecraft.network.protocol.game.ClientboundExplodePacket")
public record ExplodePacket(double x, double y, double z, float power, List<Pos> toBlow, float kx, float ky, float kz, int blockInteraction,
                            ParticleOptions smallParticle, ParticleOptions largeParticle, int soundId, String directSound, Float fixedRange)
        implements Packet {

    /** 레지스트리 소리(번호) 판. */
    public ExplodePacket(double x, double y, double z, float power, List<Pos> toBlow, float kx, float ky, float kz, int blockInteraction,
                         ParticleOptions smallParticle, ParticleOptions largeParticle, int soundId) {
        this(x, y, z, power, toBlow, kx, ky, kz, blockInteraction, smallParticle, largeParticle, soundId, null, null);
    }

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
        Types.writeVarInt(buf, blockInteraction);
        smallParticle.write(buf);   // ParticleTypes.STREAM_CODEC: 종류 번호 + 옵션
        largeParticle.write(buf);
        // SoundEvent 홀더: 레지스트리 참조면 번호+1, 직접 정의면 0 + 이름 + 고정 범위(Optional<Float>)
        if (soundId >= 0) {
            Types.writeVarInt(buf, soundId + 1);
        } else {
            Types.writeVarInt(buf, 0);
            Types.writeString(buf, directSound);
            buf.writeBoolean(fixedRange != null);
            if (fixedRange != null) buf.writeFloat(fixedRange);
        }
    }
}
