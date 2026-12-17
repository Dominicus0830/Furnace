// 엔티티에 붙어 따라다니는 소리. sound 는 "minecraft:entity.pig.ambient" 같은 이름이다.
// direct 가 참이면 레지스트리에 있어도 직접 정의로 보낸다(fixedRange 는 직접 정의에만 있다 — 값이 있으면 direct 는 저절로 참).
package org.domi.furnace.api.packet.clientbound;

import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.world.SoundCategory;

public record ClientboundSoundEntityPacket(String sound, boolean direct, Float fixedRange, SoundCategory category, int entityId,
                                           float volume, float pitch, long seed) implements ClientboundPacket, FieldBacked {

    public ClientboundSoundEntityPacket {
        Objects.requireNonNull(sound, "sound");
        Objects.requireNonNull(category, "category");
        direct = direct || fixedRange != null;
    }

    /** 레지스트리 소리(없는 이름은 직접 정의로 나간다). */
    public ClientboundSoundEntityPacket(String sound, SoundCategory category, int entityId, float volume, float pitch, long seed) {
        this(sound, false, null, category, entityId, volume, pitch, seed);
    }

    @Override
    public PacketType<ClientboundSoundEntityPacket> type() { return PacketTypes.Clientbound.SOUND_ENTITY; }

    @Override
    public PacketStruct fields() {
        Object s = sound;
        if (direct) {
            var m = new LinkedHashMap<String, Object>();
            m.put("sound_id", sound);
            m.put("range", Optional.ofNullable(fixedRange));
            s = PacketStruct.of(m);
        }
        return PacketStruct.of().with("sound", s).with("source", category.name()).with("id", entityId)
                .with("volume", volume).with("pitch", pitch).with("seed", seed);
    }

    public static ClientboundSoundEntityPacket of(PacketStruct f) {
        Object s = f.get("sound");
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
        return new ClientboundSoundEntityPacket(name, direct, range, SoundCategory.valueOf((String) f.get("source")), (Integer) f.get("id"),
                (Float) f.get("volume"), (Float) f.get("pitch"), (Long) f.get("seed"));
    }
}
