// 전투 끝. duration 은 전투 길이(틱).
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundPlayerCombatEndPacket(int duration) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundPlayerCombatEndPacket> type() { return PacketTypes.Clientbound.PLAYER_COMBAT_END; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("duration", duration); }

    public static ClientboundPlayerCombatEndPacket of(PacketStruct f) { return new ClientboundPlayerCombatEndPacket((Integer) f.get("duration")); }
}
