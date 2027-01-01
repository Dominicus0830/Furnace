// 길찾기의 "옆에 위험한 블록이 있는가"를 구역 팔레트로 먼저 거르는 길이 24칸을 모두 읽는 바닐라 순서와 같은 답을 내는지.
package org.domi.furnace.server.entity.ai.navigation;

import static org.junit.jupiter.api.Assertions.*;

import java.util.SplittableRandom;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Cow;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NeighbourDangerTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    private static PathType danger(int s) {
        if (B.is(s, "minecraft:cactus") || B.is(s, "minecraft:sweet_berry_bush")) return PathType.DANGER_OTHER;
        if (B.is(s, "minecraft:magma_block")) return PathType.DANGER_FIRE;
        if (B.is(s, "minecraft:water")) return PathType.WATER_BORDER;
        return B.is(s, "minecraft:wither_rose") ? PathType.DAMAGE_CAUTIOUS : null;
    }

    private static PathType readAll(BlockPlacementTest.TestLevel lv, int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
            if (dx == 0 && dz == 0) continue;
            PathType t = danger(lv.getBlockState(new Pos(x + dx, y + dy, z + dz)));
            if (t != null) return t;
        }
        return PathType.WALKABLE;
    }

    @Test
    void sameAsReadingEveryNeighbour() {
        var lv = new BlockPlacementTest.TestLevel();
        var ctx = new PathfindingContext(lv, new Cow(lv, lv.nextEntityId()));
        String[] blocks = {"cactus", "sweet_berry_bush", "magma_block", "water", "wither_rose", "stone", "stone", "oak_planks", "air"};
        var r = new SplittableRandom(27);
        int found = 0, none = 0;
        for (int round = 0; round < 4000; round++) {
            // 구역이 맞닿는 모서리 둘레. 가끔 비워 "예전에 있던 블록"이 팔레트에만 남게 한다
            int cx = 16 * r.nextInt(-1, 2), cy = 16 * r.nextInt(-3, 2), cz = 16 * r.nextInt(-1, 2);
            Pos p = new Pos(cx + r.nextInt(-3, 3), cy + r.nextInt(-3, 3), cz + r.nextInt(-3, 3));
            lv.setBlock(p, B.BLOCKS.defaultState("minecraft:" + (round % 200 < 60 ? "air" : blocks[r.nextInt(blocks.length)])), 2 | 16);
            for (int k = 0; k < 6; k++) {
                int x = cx + r.nextInt(-4, 4), y = cy + r.nextInt(-4, 4), z = cz + r.nextInt(-4, 4);
                PathType want = readAll(lv, x, y, z);
                assertEquals(want, WalkNodeEvaluator.checkNeighbourBlocks(ctx, x, y, z, PathType.WALKABLE), () -> x + "," + y + "," + z);
                if (want == PathType.WALKABLE) none++;
                else found++;
            }
        }
        for (int y : new int[] {lv.minBuildHeight() - 5, lv.minBuildHeight(), lv.maxBuildHeight() - 1, lv.maxBuildHeight() + 3}) {
            assertEquals(readAll(lv, 0, y, 0), WalkNodeEvaluator.checkNeighbourBlocks(ctx, 0, y, 0, PathType.WALKABLE));
        }
        assertTrue(found > 2000 && none > 2000, "위험 " + found + ", 없음 " + none);
    }
}
