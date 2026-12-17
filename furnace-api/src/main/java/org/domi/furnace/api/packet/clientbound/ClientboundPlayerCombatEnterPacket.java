// 전투 시작(본문 없음, 바닐라 클라이언트는 무시한다).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlayerCombatEnterPacket() implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundPlayerCombatEnterPacket> type() { return PacketTypes.Clientbound.PLAYER_COMBAT_ENTER; }

    @Override
    public PacketStruct fields() { return PacketStruct.of(); }

    public static ClientboundPlayerCombatEnterPacket of(PacketStruct f) { return new ClientboundPlayerCombatEnterPacket(); }
}
