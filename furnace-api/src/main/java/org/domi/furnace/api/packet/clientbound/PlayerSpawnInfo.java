// 로그인·리스폰 패킷이 함께 쓰는 스폰 정보(1.20.1 와이어에는 묶음이 없고 두 패킷에 낱낱이 들어 있다).
// dimensionType·dimension 은 "minecraft:overworld" 같은 이름, previousGameMode 는 없으면 null, lastDeathLocation 도 없으면 null.
package org.domi.furnace.api.packet.clientbound;

import java.util.Objects;
import java.util.Optional;
import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.packet.PacketStruct;
import org.domi.furnace.api.world.GlobalPos;

public record PlayerSpawnInfo(String dimensionType, String dimension, long seed, GameMode gameMode, GameMode previousGameMode, boolean debug, boolean flat,
                              GlobalPos lastDeathLocation, int portalCooldown) {

    public PlayerSpawnInfo {
        Objects.requireNonNull(dimensionType, "dimensionType");
        Objects.requireNonNull(dimension, "dimension");
        Objects.requireNonNull(gameMode, "gameMode");
    }

    /** 게임 모드 둘을 뺀 나머지 필드를 붙인다(게임 모드는 두 패킷의 필드 이름이 다르다). */
    PacketStruct common(PacketStruct s) {
        return s.with("dimension_type", dimensionType).with("dimension", dimension).with("seed", seed).with("is_debug", debug).with("is_flat", flat)
                .with("last_death_location", Optional.ofNullable(lastDeathLocation)).with("portal_cooldown", portalCooldown);
    }

    Optional<String> previousName() { return Optional.ofNullable(previousGameMode).map(Enum::name); }

    static PlayerSpawnInfo of(PacketStruct f, String gameType, String previousGameType) {
        return new PlayerSpawnInfo((String) f.get("dimension_type"), (String) f.get("dimension"), (Long) f.get("seed"), GameMode.valueOf((String) f.get(gameType)),
                ((Optional<?>) f.get(previousGameType)).map(o -> GameMode.valueOf((String) o)).orElse(null), (Boolean) f.get("is_debug"), (Boolean) f.get("is_flat"),
                ((Optional<?>) f.get("last_death_location")).map(o -> (GlobalPos) o).orElse(null), (Integer) f.get("portal_cooldown"));
    }
}
