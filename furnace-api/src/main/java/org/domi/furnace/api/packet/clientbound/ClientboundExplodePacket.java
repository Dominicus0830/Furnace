// 폭발 — 부서질 칸 목록·밀치기·입자·소리를 클라이언트에 알린다(서버가 블록을 실제로 부수는 일은 따로다).
// toBlow 는 폭발 중심 기준 ±127 안의 칸, knockback 은 플레이어 속도에 더할 값이다. 입자는 particle.Particle,
// 소리는 이름이며 direct 가 참이면 레지스트리에 있어도 직접 정의로 보낸다(fixedRange 가 있으면 저절로 직접 정의).
package org.domi.furnace.api.packet.clientbound;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.particle.Particle;
import org.domi.furnace.api.world.BlockPos;

public record ClientboundExplodePacket(double x, double y, double z, float power, List<BlockPos> toBlow, float knockbackX, float knockbackY, float knockbackZ,
                                       BlockInteraction blockInteraction, Particle smallParticles, Particle largeParticles,
                                       String sound, boolean directSound, Float soundRange) implements ClientboundPacket, FieldBacked {

    /** 바닐라 Explosion.BlockInteraction 과 같은 이름. */
    public enum BlockInteraction { KEEP, DESTROY, DESTROY_WITH_DECAY, TRIGGER_BLOCK }

    public ClientboundExplodePacket {
        toBlow = List.copyOf(Objects.requireNonNull(toBlow, "toBlow"));
        Objects.requireNonNull(blockInteraction, "blockInteraction");
        Objects.requireNonNull(smallParticles, "smallParticles");
        Objects.requireNonNull(largeParticles, "largeParticles");
        Objects.requireNonNull(sound, "sound");
        directSound = directSound || soundRange != null;
    }

    @Override
    public PacketType<ClientboundExplodePacket> type() { return PacketTypes.Clientbound.EXPLODE; }

    @Override
    public PacketStruct fields() {
        Object s = sound;
        if (directSound) {
            var m = new LinkedHashMap<String, Object>();
            m.put("sound_id", sound);
            m.put("range", Optional.ofNullable(soundRange));
            s = PacketStruct.of(m);
        }
        return PacketStruct.of().with("x", x).with("y", y).with("z", z).with("power", power).with("to_blow", toBlow)
                .with("knockback_x", knockbackX).with("knockback_y", knockbackY).with("knockback_z", knockbackZ)
                .with("block_interaction", blockInteraction.name())
                .with("small_explosion_particles", ParticleFields.toStruct(smallParticles))
                .with("large_explosion_particles", ParticleFields.toStruct(largeParticles))
                .with("explosion_sound", s);
    }

    public static ClientboundExplodePacket of(PacketStruct f) {
        List<BlockPos> blow = ((List<?>) f.get("to_blow")).stream().map(o -> (BlockPos) o).toList();
        Object s = f.get("explosion_sound");
        String name;
        boolean direct = false;
        Float range = null;
        if (s instanceof PacketStruct d) {
            name = (String) d.get("sound_id");
            range = (Float) ((Optional<?>) d.get("range")).orElse(null);
            direct = true;
        } else {
            name = (String) s;
        }
        return new ClientboundExplodePacket((Double) f.get("x"), (Double) f.get("y"), (Double) f.get("z"), (Float) f.get("power"), blow,
                (Float) f.get("knockback_x"), (Float) f.get("knockback_y"), (Float) f.get("knockback_z"),
                BlockInteraction.valueOf((String) f.get("block_interaction")),
                ParticleFields.of((PacketStruct) f.get("small_explosion_particles")), ParticleFields.of((PacketStruct) f.get("large_explosion_particles")),
                name, direct, range);
    }
}
