// spawnRadius 흩뿌리기(ServerPlayer.fudgeSpawnLocation): 난수 시작 칸 → 서로소 보폭 훑기, 반경 0·모험 모드, 막힌 자리에서 올리기.
package org.domi.furnace.server.block;

import org.domi.furnace.api.GameVersion;
import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.server.entity.Vec3;
import org.domi.furnace.server.item.ItemContext;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class SpawnLocationTest {

    @BeforeAll
    static void install() {
        ItemContext.install(new org.domi.furnace.server.data.TagRegistries(org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    @Test
    void radiusTen_firstCandidateFromRandomStart() {
        var level = new BlockPlacementTest.TestLevel();   // 평지: 잔디 꼭대기 y=-61
        Vec3 got = SpawnLocation.fudge(level, new Pos(0, -60, 0), 10, false, new LegacyRandomSource(42L));
        int start = new LegacyRandomSource(42L).nextInt(21 * 21);   // 한 번만 뽑는다
        assertEquals(new Vec3(start % 21 - 9.5, -60, start / 21 - 9.5), got);
    }

    @Test
    void zeroRadiusStillUsesOneBlockMinimumOnlyNearBorder() {
        var level = new BlockPlacementTest.TestLevel();
        // 반경 0 → 1칸짜리 격자(자기 자리)
        assertEquals(new Vec3(3.5, -60, 4.5), SpawnLocation.fudge(level, new Pos(3, -60, 4), 0, false, new LegacyRandomSource(1L)));
    }

    @Test
    void adventureSkipsScatterAndOnlyMovesUp() {
        var level = new BlockPlacementTest.TestLevel();
        assertEquals(new Vec3(5.5, -40, 5.5), SpawnLocation.fudge(level, new Pos(5, -40, 5), 10, true, new LegacyRandomSource(1L)), "공중이면 그대로");
        assertEquals(new Vec3(5.5, -60, 5.5), SpawnLocation.fudge(level, new Pos(5, -63, 5), 10, true, new LegacyRandomSource(1L)), "땅 속이면 올린다");
    }

    /** 자리마다 그 자리에 선 갓 만든 플레이어로 본다 — 발밑보다 위인 비계는 빈 모양이라 비계 기둥 안의 스폰 칸에 그대로 선다. */
    @Test
    void spawnInsideScaffoldingUsesPlayerContext() {
        var level = new BlockPlacementTest.TestLevel();
        int scaffolding = B.prop("distance").withInt(B.defaultState("minecraft:scaffolding"), 0);
        level.column(0, 0).setBlock(5, -60, 5, scaffolding);
        level.column(0, 0).setBlock(5, -59, 5, scaffolding);
        assertEquals(new Vec3(5.5, -60, 5.5), SpawnLocation.fudge(level, new Pos(5, -60, 5), 10, true, new LegacyRandomSource(1L)));
    }

    /** 되살아날 때는 막힌 자리에서 올린다. 설 만한 열이 없으면 공유 스폰 한 칸 위 그대로. */
    @Test
    void respawnRaisesAndNoColumnKeepsConstructorSpot() {
        var level = new BlockPlacementTest.TestLevel();
        int stone = B.defaultState("minecraft:stone");
        Vec3 blocked = new Vec3(3.5, -61, 4.5);
        assertEquals(new Vec3(3.5, -60, 4.5), SpawnLocation.raise(level, blocked));
        level.column(0, 0).setBlock(3, -60, 4, stone);
        level.column(0, 0).setBlock(3, -59, 4, stone);
        assertEquals(new Vec3(3.5, -58, 4.5), SpawnLocation.raise(level, blocked));
        int water = B.defaultState("minecraft:water");
        level.setBlock(new Pos(7, -60, 7), water, 2);
        assertEquals(new Vec3(7.5, -59, 7.5), SpawnLocation.fudge(level, new Pos(7, -60, 7), 0, false, new LegacyRandomSource(1L)));
    }

    @Test
    void waterColumnIsNotASpawn() {
        var level = new BlockPlacementTest.TestLevel();
        int water = org.domi.furnace.server.world.BlockRegistry.load("blocks/" + GameVersion.RESOURCE_TAG + ".txt").defaultStateId("minecraft:water");
        level.setBlock(new Pos(2, -60, 2), water, 2);
        assertNull(SpawnLocation.overworldRespawnPos(level, 2, 2));
        assertEquals(new Pos(1, -60, 2), SpawnLocation.overworldRespawnPos(level, 1, 2));
    }
}
