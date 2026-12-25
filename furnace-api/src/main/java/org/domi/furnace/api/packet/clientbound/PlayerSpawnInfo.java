// 로그인·리스폰 패킷이 함께 쓰는 스폰 정보(바닐라 CommonPlayerSpawnInfo).
// dimensionType·dimension 은 "minecraft:overworld" 같은 이름, previousGameMode 는 없으면 null, lastDeathLocation 도 없으면 null. seaLevel 은 그 차원의 해수면(오버월드 63).
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.world.GlobalPos;

public record PlayerSpawnInfo(String dimensionType, String dimension, long seed, GameMode gameMode, GameMode previousGameMode, boolean debug, boolean flat,
                              GlobalPos lastDeathLocation, int portalCooldown, int seaLevel) {

    public PlayerSpawnInfo {
        Objects.requireNonNull(dimensionType, "dimensionType");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(gameMode, "gameMode");
    }

    PacketStruct toStruct() {
        return PacketStruct.of().with("dimension_type", dimensionType).with("dimension", dimension).with("seed", seed).with("game_type", gameMode.name())
                .with("previous_game_type", Optional.ofNullable(previousGameMode).map(Enum::name)).with("is_debug", debug).with("is_flat", flat)
                .with("last_death_location", Optional.ofNullable(lastDeathLocation)).with("portal_cooldown", portalCooldown)
                .with("sea_level", seaLevel);
    }

    static PlayerSpawnInfo of(PacketStruct f) {
        return new PlayerSpawnInfo((String) f.get("dimension_type"), (String) f.get("dimension"), (Long) f.get("seed"), GameMode.valueOf((String) f.get("game_type")),
                ((Optional<?>) f.get("previous_game_type")).map(o -> GameMode.valueOf((String) o)).orElse(null), (Boolean) f.get("is_debug"), (Boolean) f.get("is_flat"),
                ((Optional<?>) f.get("last_death_location")).map(o -> (GlobalPos) o).orElse(null), (Integer) f.get("portal_cooldown"), (Integer) f.get("sea_level"));
    }
}
