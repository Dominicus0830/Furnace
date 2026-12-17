// 플레이 단계 시작(접속 직후 한 번). levels 는 서버의 차원 이름 목록(중복 없음), maxPlayers 는 서버 목록 표시용이다.
package org.domi.furnace.api.packet.clientbound;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.FieldBacked;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;

public record ClientboundLoginPacket(int playerId, boolean hardcore, List<String> levels, int maxPlayers, int chunkRadius, int simulationDistance,
                                     boolean reducedDebugInfo, boolean showDeathScreen, boolean doLimitedCrafting, PlayerSpawnInfo spawnInfo,
                                     boolean enforcesSecureChat) implements ClientboundPacket, FieldBacked {

    public ClientboundLoginPacket {
        levels = List.copyOf(Objects.requireNonNull(levels, "levels"));
        Objects.requireNonNull(spawnInfo, "spawnInfo");
    }

    @Override
    public PacketType<ClientboundLoginPacket> type() { return PacketTypes.Clientbound.LOGIN; }

    @Override
    public PacketStruct fields() {
        return PacketStruct.of().with("player_id", playerId).with("hardcore", hardcore).with("levels", levels).with("max_players", maxPlayers)
                .with("chunk_radius", chunkRadius).with("simulation_distance", simulationDistance).with("reduced_debug_info", reducedDebugInfo)
                .with("show_death_screen", showDeathScreen).with("do_limited_crafting", doLimitedCrafting)
                .with("common_player_spawn_info", spawnInfo.toStruct()).with("enforces_secure_chat", enforcesSecureChat);
    }

    public static ClientboundLoginPacket of(PacketStruct f) {
        List<String> levels = new ArrayList<>();
        for (Object o : (List<?>) f.get("levels")) levels.add((String) o);
        return new ClientboundLoginPacket((Integer) f.get("player_id"), (Boolean) f.get("hardcore"), levels, (Integer) f.get("max_players"), (Integer) f.get("chunk_radius"),
                (Integer) f.get("simulation_distance"), (Boolean) f.get("reduced_debug_info"), (Boolean) f.get("show_death_screen"), (Boolean) f.get("do_limited_crafting"),
                PlayerSpawnInfo.of((PacketStruct) f.get("common_player_spawn_info")), (Boolean) f.get("enforces_secure_chat"));
    }
}
