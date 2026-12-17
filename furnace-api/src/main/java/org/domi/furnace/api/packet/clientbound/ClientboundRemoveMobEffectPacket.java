// 상태 효과 지우기. effect 는 "minecraft:speed" 같은 이름.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundRemoveMobEffectPacket(int entityId, String effect) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundRemoveMobEffectPacket> type() { return PacketTypes.Clientbound.REMOVE_MOB_EFFECT; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("entity_id", entityId).with("effect", effect); }

    public static ClientboundRemoveMobEffectPacket of(PacketStruct f) { return new ClientboundRemoveMobEffectPacket((Integer) f.get("entity_id"), (String) f.get("effect")); }
}
