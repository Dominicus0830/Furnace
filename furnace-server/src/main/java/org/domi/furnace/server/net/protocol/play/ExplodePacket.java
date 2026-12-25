// 폭발(clientbound explode): 중심·플레이어 밀림(선택)·입자(옵션 포함)·소리 홀더. 부서진 칸은 블록 갱신으로 따로 간다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

/** @param knockback 이 플레이어가 받는 밀림 {x,y,z}, 없으면 null */
@VanillaPort("net.minecraft.network.protocol.game.ClientboundExplodePacket")
public record ExplodePacket(double x, double y, double z, double[] knockback, ParticleOptions particle, int soundId, String directSound, Float fixedRange)
        implements Packet {

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_EXPLODE;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeBoolean(knockback != null);
        if (knockback != null) for (int i = 0; i < 3; i++) buf.writeDouble(knockback[i]);
        particle.write(buf);   // ParticleTypes.STREAM_CODEC: 종류 번호 + 옵션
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
