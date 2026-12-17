// 죽음 화면. playerId 는 죽은 플레이어(받는 사람 자신), message 는 죽음 화면에 보일 글.
package org.domi.furnace.api.packet.clientbound;

import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.text.Text;

public record ClientboundPlayerCombatKillPacket(int playerId, Text message) implements ClientboundPacket, FieldBacked {

    @Override
    public PacketType<ClientboundPlayerCombatKillPacket> type() { return PacketTypes.Clientbound.PLAYER_COMBAT_KILL; }

    @Override
    public PacketStruct fields() { return PacketStruct.of().with("player_id", playerId).with("message", message); }

    public static ClientboundPlayerCombatKillPacket of(PacketStruct f) { return new ClientboundPlayerCombatKillPacket((Integer) f.get("player_id"), (Text) f.get("message")); }
}
