// 폭발 — 중심·반경·부서진 칸 수·이 플레이어가 받는 밀림·입자 하나·소리·블록 입자들을 클라이언트에 알린다(부서진 칸은 블록 갱신으로 따로 간다).
// knockback 은 플레이어 속도에 더할 값이고 없으면 null. 입자는 particle.Particle,
// 소리는 이름이며 direct 가 참이면 레지스트리에 있어도 직접 정의로 보낸다(fixedRange 가 있으면 저절로 직접 정의).
// blockParticles 는 부서진 칸에서 나는 입자(무게 순서로 뽑는다)이고 DEFAULT_BLOCK_PARTICLES 가 바닐라 기본이다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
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

public record ClientboundExplodePacket(double x, double y, double z, float radius, int blockCount, Knockback knockback, Particle particle,
                                       String sound, boolean directSound, Float soundRange, List<BlockParticle> blockParticles) implements ClientboundPacket, FieldBacked {

    public record Knockback(double x, double y, double z) {}

    /** 부서진 칸에서 나는 입자 하나: 흩어지는 크기·속도 배수와 뽑힐 무게. */
    public record BlockParticle(Particle particle, float scaling, float speed, int weight) {
        public BlockParticle { Objects.requireNonNull(particle, "particle"); }
    }

    /** 바닐라 보통 폭발의 블록 입자. */
    public static final List<BlockParticle> DEFAULT_BLOCK_PARTICLES = List.of(
            new BlockParticle(Particle.of("minecraft:poof"), 0.5F, 1.0F, 1), new BlockParticle(Particle.of("minecraft:smoke"), 1.0F, 1.0F, 1));

    public ClientboundExplodePacket {
        blockParticles = List.copyOf(blockParticles);
        Objects.requireNonNull(particle, "particle");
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
        List<Object> blocks = new ArrayList<>();
        for (BlockParticle b : blockParticles) {
            blocks.add(PacketStruct.of().with("particle", ParticleFields.toStruct(b.particle())).with("scaling", b.scaling()).with("speed", b.speed()).with("weight", b.weight()));
        }
        return PacketStruct.of().with("center", vec(x, y, z)).with("radius", radius).with("block_count", blockCount)
                .with("player_knockback", Optional.ofNullable(knockback).map(k -> vec(k.x(), k.y(), k.z())))
                .with("explosion_particle", ParticleFields.toStruct(particle))
                .with("explosion_sound", s)
                .with("block_particles", blocks);
    }

    public static ClientboundExplodePacket of(PacketStruct f) {
        PacketStruct center = (PacketStruct) f.get("center");
        Knockback knockback = ((Optional<?>) f.get("player_knockback")).map(o -> {
            PacketStruct k = (PacketStruct) o;
            return new Knockback((Double) k.get("x"), (Double) k.get("y"), (Double) k.get("z"));
        }).orElse(null);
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
        List<BlockParticle> blocks = new ArrayList<>();
        for (Object o : (List<?>) f.get("block_particles")) {
            PacketStruct b = (PacketStruct) o;
            blocks.add(new BlockParticle(ParticleFields.of((PacketStruct) b.get("particle")), (Float) b.get("scaling"), (Float) b.get("speed"), (Integer) b.get("weight")));
        }
        return new ClientboundExplodePacket((Double) center.get("x"), (Double) center.get("y"), (Double) center.get("z"),
                (Float) f.get("radius"), (Integer) f.get("block_count"), knockback,
                ParticleFields.of((PacketStruct) f.get("explosion_particle")), name, direct, range, blocks);
    }

    private static PacketStruct vec(double x, double y, double z) { return PacketStruct.of().with("x", x).with("y", y).with("z", z); }
}
