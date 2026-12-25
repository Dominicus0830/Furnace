// 스폰 비용이 있는 종류 표(mayHaveCost)가 비용 표와 늘 맞는가 — 거짓이면 바이옴을 찾지 않고 비용 없음으로 본다.
package org.domi.furnace.server.entity.spawn;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BiomeSpawnsCostTest {
    @Test
    void tracksEveryTable() {
        assertNotNull(BiomeSpawns.cost("minecraft:warped_forest", "minecraft:enderman"));
        assertTrue(BiomeSpawns.mayHaveCost("minecraft:enderman"));
        assertTrue(BiomeSpawns.mayHaveCost("minecraft:ghast"));
        assertFalse(BiomeSpawns.mayHaveCost("minecraft:zombie"));
        BiomeSpawns.putCustom("test:costly", 0.1F, Map.of(), Map.of("minecraft:zombie", new BiomeSpawns.SpawnCost(0.7, 0.15)));
        try {
            assertTrue(BiomeSpawns.mayHaveCost("minecraft:zombie"));
            assertTrue(BiomeSpawns.mayHaveCost("minecraft:enderman"));
        } finally {
            BiomeSpawns.removeCustom("test:costly");
        }
        assertFalse(BiomeSpawns.mayHaveCost("minecraft:zombie"));
    }
}
