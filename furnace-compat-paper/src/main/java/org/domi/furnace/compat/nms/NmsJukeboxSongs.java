package org.domi.furnace.compat.nms;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.JukeboxSong;

/**
 * 노래 정의 JSON → {@link JukeboxSong}(2026-12-22). Paper 의 DIRECT_CODEC 은 글 코덱(ComponentSerialization.CODEC)이 막혀 있어 만들어지지 않는다 —
 * 칸이 넷뿐이라 손으로 읽는다. 글 코덱이 이어지면 {@link NmsDataDrivenRegistries} 가 저절로 Paper 코덱을 쓴다.
 */
final class NmsJukeboxSongs {
    private NmsJukeboxSongs() {}

    static JukeboxSong read(JsonObject o) {
        return new JukeboxSong(sound(o.get("sound_event")), Component.Serializer.fromJson(o.get("description").toString(), RegistryAccess.SERVER),
                o.get("length_in_seconds").getAsFloat(), o.get("comparator_output").getAsInt());
    }

    /** 바닐라 SoundEvent.CODEC: 이름이면 레지스트리 항목, 객체면 그 자리에서 정의한 소리. */
    private static Holder<SoundEvent> sound(JsonElement e) {
        if (e.isJsonPrimitive()) {
            ResourceLocation id = ResourceLocation.parse(e.getAsString());
            return BuiltInRegistries.SOUND_EVENT.getHolder(id).orElseThrow(() -> new IllegalStateException("unknown sound event " + id));
        }
        JsonObject o = e.getAsJsonObject();
        ResourceLocation id = ResourceLocation.parse(o.get("sound_id").getAsString());
        return Holder.direct(o.has("range") ? SoundEvent.createFixedRangeEvent(id, o.get("range").getAsFloat()) : SoundEvent.createVariableRangeEvent(id));
    }
}
