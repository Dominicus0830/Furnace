// 무작위 지형(울타리·물·용암·문·레일·꿀·선인장·가루눈·반 블록 섞음)에서 여러 몹이 찾은 길의 노드·비용·종류가 노드 표를 바꾸기 전과 같은지
// (해시는 1.20.1 길찾기 규칙으로 잰 값), 잇달아 찾기(batch)와 후보 뽑기(JumpCandidates)가 따로 하는 것과 같은지 본다.
package org.domi.furnace.server.entity.ai;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockPlacementTest;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.ai.navigation.Path;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PathIdentityTest {

    @BeforeAll
    static void install() {
        org.domi.furnace.server.item.ItemContext.install(new org.domi.furnace.server.data.TagRegistries(
                org.domi.furnace.server.net.registry.RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt")));
    }

    private static final String[] BLOCKS = {"stone", "stone", "stone", "dirt", "oak_fence", "water", "lava", "oak_door", "rail", "honey_block",
            "cactus", "powder_snow", "oak_slab", "oak_leaves", "oak_trapdoor", "cobblestone_wall", "magma_block", "soul_sand"};
    private static final String[] MOBS = {"villager", "frog", "goat", "spider", "bee", "dolphin", "drowned", "iron_golem", "chicken", "wolf"};

    static ChunkLevel terrain(SplittableRandom r) {
        var level = new BlockPlacementTest.TestLevel();
        for (int i = 0; i < 420; i++) {
            Pos p = new Pos(r.nextInt(-14, 15), r.nextInt(-61, -55), r.nextInt(-14, 15));
            level.setBlock(p, B.defaultState(BLOCKS[r.nextInt(BLOCKS.length)]), 2);
        }
        return level;
    }

    static Mob mob(ChunkLevel level, String type, SplittableRandom r) {
        Mob m = (Mob) Entities.create(level, "minecraft:" + type);
        m.moveTo(r.nextInt(-6, 7) + 0.5, -60 + r.nextInt(3), r.nextInt(-6, 7) + 0.5, 0, 0);
        m.setOnGround(true);
        seed(m, r.nextLong());   // 벌은 시작 칸을 몹 난수로 고른다
        return m;
    }

    static void seed(Mob m, long v) { ((org.domi.furnace.server.block.LegacyRandomSource) m.random()).setSeed(v); }

    static String text(Path p) {
        if (p == null) return "-";
        StringBuilder s = new StringBuilder().append(p.canReach()).append(p.getDistToTarget());
        for (int i = 0; i < p.getNodeCount(); i++) {
            var n = p.getNode(i);
            s.append('|').append(n.x).append(',').append(n.y).append(',').append(n.z).append(n.type).append(n.costMalus).append(',').append(n.g);
        }
        return s.toString();
    }

    @Test
    void pathsOnRandomTerrainAreUnchanged() {
        long hash = 7;
        int found = 0;
        for (int seed = 0; seed < 40; seed++) {
            SplittableRandom r = new SplittableRandom(seed);
            ChunkLevel level = terrain(r);
            for (String type : MOBS) {
                Mob m = mob(level, type, r);
                for (int k = 0; k < 6; k++) {
                    Path p = m.getNavigation().createPath(new Pos(r.nextInt(-14, 15), r.nextInt(-61, -55), r.nextInt(-14, 15)), r.nextInt(2));
                    if (p != null) found++;
                    hash = hash * 31 + text(p).hashCode();
                }
            }
        }
        assertTrue(found > 1000, "길을 너무 적게 찾았다: " + found);
        assertEquals("80e2be8676cd80e5/2400", Long.toHexString(hash) + "/" + found);
    }

    @Test
    void batchedSearchesMatchSeparateOnes() {
        for (int seed = 100; seed < 115; seed++) {
            SplittableRandom r = new SplittableRandom(seed);
            ChunkLevel level = terrain(r);
            for (String type : MOBS) {
                Mob m = mob(level, type, r);
                List<Pos> targets = new ArrayList<>();
                for (int k = 0; k < 12; k++) targets.add(new Pos(r.nextInt(-10, 11), r.nextInt(-61, -56), r.nextInt(-10, 11)));
                List<String> apart = new ArrayList<>(), batched = new ArrayList<>();
                long rng = r.nextLong();
                seed(m, rng);
                for (Pos t : targets) apart.add(text(m.getNavigation().createPath(t, 8, 0)));
                seed(m, rng);
                m.getNavigation().batch(() -> {
                    for (Pos t : targets) batched.add(text(m.getNavigation().createPath(t, 8, 0)));
                });
                assertEquals(apart, batched, type + " seed " + seed);
            }
        }
    }

    /** 바닐라처럼 목록을 훑어 고른 것과 같은 난수에서 같은 칸이 같은 차례로 나온다. */
    @Test
    void jumpCandidatesComeOutInTheVanillaOrder() {
        record Jump(Pos pos, int weight) { }
        int[][] sizes = {{5, 5}, {4, 2}, {1, 1}};   // 너비, 높이(염소, 개구리, 가장 작은 것)
        for (int[] size : sizes) {
            int w = size[0], h = size[1];
            Pos c = new Pos(10, 64, -7);
            List<Jump> list = new ArrayList<>();
            for (int z = c.z() - w; z <= c.z() + w; z++) for (int y = c.y() - h; y <= c.y() + h; y++) for (int x = c.x() - w; x <= c.x() + w; x++) {
                int dx = c.x() - x, dy = c.y() - y, dz = c.z() - z;
                if (dx != 0 || dy != 0 || dz != 0) list.add(new Jump(new Pos(x, y, z), dx * dx + dy * dy + dz * dz));
            }
            var mine = new org.domi.furnace.server.entity.ai.behavior.JumpCandidates(c, w, h);
            var a = org.domi.furnace.server.block.RandomSource.create(42);
            var b = org.domi.furnace.server.block.RandomSource.create(42);
            while (!list.isEmpty()) {
                int roll = a.nextInt(list.stream().mapToInt(Jump::weight).sum()), i = 0;
                while ((roll -= list.get(i).weight()) >= 0) i++;
                assertFalse(mine.isEmpty());
                assertEquals(list.remove(i).pos(), mine.take(b));
            }
            assertTrue(mine.isEmpty());
            assertNull(mine.take(b));
            assertEquals(a.nextInt(), b.nextInt());
        }
    }
}
