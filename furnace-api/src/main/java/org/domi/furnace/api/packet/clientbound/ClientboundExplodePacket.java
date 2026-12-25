// 폭발 — 중심·이 플레이어가 받는 밀림·입자 하나·소리를 클라이언트에 알린다(부서진 칸은 블록 갱신으로 따로 간다).
// knockback 은 플레이어 속도에 더할 값이고 없으면 null. 입자는 particle.Particle,
// 소리는 이름이며 direct 가 참이면 레지스트리에 있어도 직접 정의로 보낸다(fixedRange 가 있으면 저절로 직접 정의).
package org.domi.furnace.api.packet.clientbound;

import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.particle.Particle;

public record ClientboundExplodePacket(double x, double y, double z, Knockback knockback, Particle particle,
                                       String sound, boolean directSound, Float soundRange) implements ClientboundPacket, FieldBacked {

    public record Knockback(double x, double y, double z) {}

    public ClientboundExplodePacket {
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
        return PacketStruct.of().with("center", vec(x, y, z))
                .with("player_knockback", Optional.ofNullable(knockback).map(k -> vec(k.x(), k.y(), k.z())))
                .with("explosion_particle", ParticleFields.toStruct(particle))
                .with("explosion_sound", s);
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
        return new ClientboundExplodePacket((Double) center.get("x"), (Double) center.get("y"), (Double) center.get("z"), knockback,
                ParticleFields.of((PacketStruct) f.get("explosion_particle")), name, direct, range);
    }

    private static PacketStruct vec(double x, double y, double z) { return PacketStruct.of().with("x", x).with("y", y).with("z", z); }
}
