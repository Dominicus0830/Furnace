// PlayerNaturallySpawnCreaturesEvent: 플레이어마다 묻고, 반경을 줄이거나 취소한 플레이어 둘레에서만 자연 스폰이 줄어든다(Paper ChunkMap.anyPlayerCloseEnoughForSpawning).
package org.domi.furnace.server.world;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class NaturalSpawnRadiusTest {

    private static Player at(int id, double x) {
        var p = new Player(id, UUID.randomUUID(), "P" + id, new org.domi.furnace.server.ConcurrentEmbeddedChannel());
        p.applyMove(x, -60, 8, 0, 0, true);
        return p;
    }

    private static java.util.function.LongPredicate near(Map<Player, Integer> answers, int view, List<Player> players) {
        return RegionLevel.naturalSpawnNear(new GameEvents() {
            @Override public int naturalSpawnRadius(Player player, int radius) {
                assertEquals(Math.min(8, view), radius);
                return answers.getOrDefault(player, radius);
            }
        }, players, view, 8);
    }

    @Test
    void onlyChangedPlayersLoseSpawns() {
        var a = at(1, 8);
        var b = at(2, 1008);
        assertNull(near(Map.of(), 10, List.of(a, b)), "아무도 바꾸지 않으면 늘 하던 판정 그대로");
        var cancelled = near(Map.of(a, -1), 10, List.of(a, b));
        assertFalse(cancelled.test(Regionizer.chunkKey(1, 0)));
        assertTrue(cancelled.test(Regionizer.chunkKey(64, 0)));
        var small = near(Map.of(a, 2), 5, List.of(a, b));
        assertTrue(small.test(Regionizer.chunkKey(1, 0)));
        assertFalse(small.test(Regionizer.chunkKey(2, 0)), "반경 2 는 가운데까지 32 블록 안");
        assertTrue(small.test(Regionizer.chunkKey(69, 0)), "바꾸지 않은 플레이어는 128 블록");
    }

    @Test
    void configuredRangeNarrowsSpawnsForEveryone() {
        var near = RegionLevel.naturalSpawnNear(new GameEvents() { }, List.of(at(1, 8)), 10, 3);   // furnace.yml mob-spawning.range-chunks: 3
        assertTrue(near.test(Regionizer.chunkKey(2, 0)));
        assertFalse(near.test(Regionizer.chunkKey(3, 0)));
    }
}
