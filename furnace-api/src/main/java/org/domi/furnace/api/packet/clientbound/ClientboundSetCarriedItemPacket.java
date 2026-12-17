// 손에 든 핫바 칸 바꾸기(0~8, 와이어 i8).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundSetCarriedItemPacket(int slot) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundSetCarriedItemPacket> type() { return PacketTypes.Clientbound.SET_CARRIED_ITEM; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("slot", slot); }

    public static ClientboundSetCarriedItemPacket of(PacketStruct f) { return new ClientboundSetCarriedItemPacket((Integer) f.get("slot")); }
}
