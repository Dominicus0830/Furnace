// 상태 효과 걸기·갱신. effect 는 "minecraft:speed" 같은 이름, amplifier 0 이 레벨 1, flags 비트(1 약한 효과 2 입자 4 아이콘 8 블렌드).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateMobEffectPacket(int entityId, String effect, int amplifier, int durationTicks, byte flags) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundUpdateMobEffectPacket> type() { return PacketTypes.Clientbound.UPDATE_MOB_EFFECT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("effect", effect).with("effect_amplifier", amplifier).with("effect_duration_ticks", durationTicks).with("flags", flags); }

    public static ClientboundUpdateMobEffectPacket of(PacketStruct f) { return new ClientboundUpdateMobEffectPacket((Integer) f.get("entity_id"), (String) f.get("effect"), (Integer) f.get("effect_amplifier"), (Integer) f.get("effect_duration_ticks"), (Byte) f.get("flags")); }
}
