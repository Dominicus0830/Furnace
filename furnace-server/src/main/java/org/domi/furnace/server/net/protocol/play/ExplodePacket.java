// 폭발(clientbound explode): 중심·반경·부순 칸 수·플레이어 밀림(선택)·입자(옵션 포함)·소리 홀더·블록 입자 목록(무게 있는 목록). 부서진 칸은 블록 갱신으로 따로 간다.
package org.domi.furnace.server.net.protocol.play;

import io.netty.buffer.ByteBuf;
import java.util.List;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.Packet;
import org.domi.furnace.server.net.protocol.PacketIds;

/**
 * @param blockCount 광선이 닿은 칸 수(클라이언트가 블록 입자 수를 정한다)
 * @param knockback 이 플레이어가 받는 밀림 {x,y,z}, 없으면 null
 */
@VanillaPort("net.minecraft.network.protocol.game.ClientboundExplodePacket")
public record ExplodePacket(double x, double y, double z, float radius, int blockCount, double[] knockback, ParticleOptions particle, int soundId,
                            String directSound, Float fixedRange, List<BlockParticle> blockParticles)
        implements Packet {

    /** ExplosionParticleInfo 와 무게. */
    public record BlockParticle(ParticleOptions particle, float scaling, float speed, int weight) {}

    /** Level.DEFAULT_EXPLOSION_BLOCK_PARTICLES. */
    public static final List<BlockParticle> DEFAULT_BLOCK_PARTICLES = List.of(
            new BlockParticle(ParticleOptions.simple("poof"), 0.5F, 1.0F, 1), new BlockParticle(ParticleOptions.simple("smoke"), 1.0F, 1.0F, 1));

    public static final int ID = PacketIds.PLAY_CLIENTBOUND_EXPLODE;

    @Override public int id() { return ID; }

    @Override
    public void write(ByteBuf buf) {
        buf.writeDouble(x);
        buf.writeDouble(y);
        buf.writeDouble(z);
        buf.writeFloat(radius);
        buf.writeInt(blockCount);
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
        Types.writeVarInt(buf, blockParticles.size());
        for (BlockParticle b : blockParticles) {
            b.particle().write(buf);
            buf.writeFloat(b.scaling());
            buf.writeFloat(b.speed());
            Types.writeVarInt(buf, b.weight());
        }
    }
}
