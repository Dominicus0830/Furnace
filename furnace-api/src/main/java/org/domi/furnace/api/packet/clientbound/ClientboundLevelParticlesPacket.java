// 입자 뿌리기. count 가 0 이면 입자 하나를 (xDist, yDist, zDist)×maxSpeed 방향·속도로 쏘고, 1 이상이면 그 수만큼 가우스 분포(xDist… 표준편차)로 흩뿌린다(바닐라 클라이언트).
// overrideLimiter 가 참이면 거리 제한을, alwaysShow 가 참이면 클라이언트의 입자 설정(최소)까지 넘어 보인다. 입자 값은 particle.Particle.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.particle.Particle;

public record ClientboundLevelParticlesPacket(boolean overrideLimiter, boolean alwaysShow, double x, double y, double z, float xDist, float yDist, float zDist,
        float maxSpeed, int count, Particle particle) implements ClientboundPacket, FieldBacked {

    public ClientboundLevelParticlesPacket { Objects.requireNonNull(particle, "particle"); }

    /** 한 자리에 count 개, 퍼짐·속도 없이. */
    public ClientboundLevelParticlesPacket(Particle particle, double x, double y, double z, int count) { this(false, false, x, y, z, 0f, 0f, 0f, 0f, count, particle); }

    @Override
    public PacketType<ClientboundLevelParticlesPacket> type() { return PacketTypes.Clientbound.LEVEL_PARTICLES; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("override_limiter", overrideLimiter).with("always_show", alwaysShow).with("x", x).with("y", y).with("z", z)
                .with("x_dist", xDist).with("y_dist", yDist).with("z_dist", zDist).with("max_speed", maxSpeed).with("count", count)
                .with("particle", ParticleFields.toStruct(particle));
    }

    public static ClientboundLevelParticlesPacket of(PacketStruct f) {
        return new ClientboundLevelParticlesPacket((Boolean) f.get("override_limiter"), (Boolean) f.get("always_show"), (Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"),
                (Float) f.get("x_dist"), (Float) f.get("y_dist"), (Float) f.get("z_dist"), (Float) f.get("max_speed"), (Integer) f.get("count"),
                ParticleFields.of((PacketStruct) f.get("particle")));
    }
}
