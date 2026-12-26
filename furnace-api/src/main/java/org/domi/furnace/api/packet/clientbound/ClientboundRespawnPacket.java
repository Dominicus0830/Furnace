// 리스폰(차원 이동·죽음 뒤 부활). dataToKeep 비트: 1 = 속성 수정자 유지, 2 = 엔티티 데이터 유지(3 = 둘 다).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundRespawnPacket(PlayerSpawnInfo spawnInfo, byte dataToKeep) implements ClientboundPacket, FieldBacked {

    public ClientboundRespawnPacket { Objects.requireNonNull(spawnInfo, "spawnInfo"); }

    @Override
    public PacketType<ClientboundRespawnPacket> type() { return PacketTypes.Clientbound.RESPAWN; }

    @Override
    public PacketStruct fields() { return spawnInfo.common(PacketStruct.of()).with("player_game_type", spawnInfo.gameMode().name())
            .with("previous_player_game_type", spawnInfo.previousName()).with("data_to_keep", dataToKeep); }

    public static ClientboundRespawnPacket of(PacketStruct f) {
        return new ClientboundRespawnPacket(PlayerSpawnInfo.of(f, "player_game_type", "previous_player_game_type"), (Byte) f.get("data_to_keep"));
    }
}
