// 상태 효과 걸기·갱신. effect 는 "minecraft:speed" 같은 이름, amplifier 0 이 레벨 1, flags 비트(1 약한 효과 2 입자 4 아이콘 8 은 1.20.1 에 없음).
// amplifier 는 와이어에서 i8 이다(-128~127). factorData 는 어둠 효과의 시야 계수(바닐라 MobEffectInstance.FactorData), 없으면 empty.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundUpdateMobEffectPacket(int entityId, String effect, int amplifier, int durationTicks, byte flags, Optional<NbtCompound> factorData)
        implements ClientboundPacket, FieldBacked {

    public ClientboundUpdateMobEffectPacket {
        if (amplifier < Byte.MIN_VALUE || amplifier > Byte.MAX_VALUE) throw new IllegalArgumentException("amplifier out of range (-128~127): " + amplifier);
        Objects.requireNonNull(factorData, "factorData");
    }

    public ClientboundUpdateMobEffectPacket(int entityId, String effect, int amplifier, int durationTicks, byte flags) {
        this(entityId, effect, amplifier, durationTicks, flags, Optional.empty());
    }

    @Override
    public PacketType<ClientboundUpdateMobEffectPacket> type() { return PacketTypes.Clientbound.UPDATE_MOB_EFFECT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("effect", effect).with("effect_amplifier", (byte) amplifier).with("effect_duration_ticks", durationTicks).with("flags", flags).with("factor_data", factorData); }

    public static ClientboundUpdateMobEffectPacket of(PacketStruct f) { return new ClientboundUpdateMobEffectPacket((Integer) f.get("entity_id"), (String) f.get("effect"), (Byte) f.get("effect_amplifier"), (Integer) f.get("effect_duration_ticks"), (Byte) f.get("flags"),
                ((Optional<?>) f.get("factor_data")).map(o -> (NbtCompound) o)); }
}
