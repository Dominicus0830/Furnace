// furnace.yml growth-height·frosted-ice·liquids·tick-rates.mob-spawner·explosions·entity-save-limit: 값을 바꾼 만큼만 달라지고 묶음을 끄면 기본 동작.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.entity.SpawnerBlockEntity;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.data.TagRegistries;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockGameSettingsTest {

    @BeforeAll
    static void install() { ItemContext.install(new TagRegistries(RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"))); }

    private static final class Level extends BlockPlacementTest.TestLevel {
        final GameValues game;
        final RandomSource rnd = RandomSource.create(5);

        Level(String yaml) { game = yaml == null ? GameValues.DEFAULT : GameTest.values(yaml); }

        @Override public GameValues game() { return game; }
        @Override public RandomSource random() { return rnd; }
        @Override public boolean hasNearbyAlivePlayerThatAffectsSpawning(double x, double y, double z, double range) { return true; }
        @Override public int getRawBrightness(Pos pos, int skyDarken) { return 15; }

        int height(String block, int x, int z) {
            int n = 0;
            while (B.is(getBlockState(new Pos(x, -60 + n, z)), block)) n++;
            return n;
        }
    }

    /** 심고 무작위 틱을 오래 돌린 뒤의 키(여러 그루 중 가장 큰 것과 작은 것). */
    private static int[] grow(String yaml, String block, String soil) {
        Level level = new Level(yaml);
        int max = 0, min = 999;
        for (int x = 0; x < 16; x += 4) {
            level.setBlock(new Pos(x, -61, 0), B.defaultState(soil), 18);
            level.setBlock(new Pos(x + 1, -61, 0), B.defaultState("minecraft:water"), 18);
            level.setBlock(new Pos(x, -60, 0), B.defaultState(block), 18);
            for (int i = 0; i < 3000; i++) {
                Pos top = new Pos(x, -61 + level.height(block, x, 0), 0);
                int st = level.getBlockState(top);
                BlockBehaviors.of(st).randomTick(st, level, top, level.rnd);
            }
            max = Math.max(max, level.height(block, x, 0));
            min = Math.min(min, level.height(block, x, 0));
        }
        return new int[] {min, max};
    }

    @Test
    void plantsStopAtTheirHeight() {
        assertArrayEquals(new int[] {3, 3}, grow(null, "minecraft:sugar_cane", "minecraft:dirt"));
        assertArrayEquals(new int[] {6, 6}, grow("growth-height: {sugar-cane: 6}\n", "minecraft:sugar_cane", "minecraft:dirt"));
        assertArrayEquals(new int[] {3, 3}, grow("growth-height: {enabled: false, sugar-cane: 6}\n", "minecraft:sugar_cane", "minecraft:dirt"));
        // 1.21.8: 나이 8 에 선인장 꽃이 피면 그 선인장은 더 안 자라므로 최고 높이만 본다
        assertEquals(3, grow(null, "minecraft:cactus", "minecraft:sand")[1]);
        assertArrayEquals(new int[] {1, 1}, grow("growth-height: {cactus: 1}\n", "minecraft:cactus", "minecraft:sand"));
        int[] bamboo = grow(null, "minecraft:bamboo", "minecraft:dirt");
        assertTrue(bamboo[0] >= 12 && bamboo[1] <= 16, bamboo[0] + "~" + bamboo[1]);
        int[] tall = grow("growth-height: {bamboo-max: 30, bamboo-min: 28}\n", "minecraft:bamboo", "minecraft:dirt");
        assertTrue(tall[0] >= 29 && tall[1] <= 30, tall[0] + "~" + tall[1]);
    }

    private static int meltTicks(String yaml) {
        Level level = new Level(yaml);
        Pos p = new Pos(0, -50, 0);
        level.setBlock(p, B.defaultState("minecraft:frosted_ice"), 18);
        level.scheduleTick(p, B.id("minecraft:frosted_ice"), 1);
        for (int i = 1; i <= 2000; i++) {
            level.runScheduledTicks();
            if (!B.is(level.getBlockState(p), "minecraft:frosted_ice")) return i;
        }
        return -1;
    }

    @Test
    void frostedIceMeltsAtItsPace() {
        // 1.21.1: 나이가 오를 때마다 onPlace 가 60~120틱을 먼저 예약해 네 단계 × 60~120틱. min/max-ticks 는 안 늙은 틱의 재예약에만 쓰인다(Paper 같음)
        int normal = meltTicks(null);
        assertTrue(normal >= 240 && normal <= 482, "네 단계 × 60~120틱: " + normal);
        assertEquals(-1, meltTicks("frosted-ice: {melts: false}\n"));
    }

    /** 원천에서 3칸 떨어진 곳에 닿기까지의 틱. */
    private static int flowTicks(String yaml, String fluid, boolean besideLava) {
        Level level = new Level(yaml);
        if (besideLava) for (int x = 0; x < 4; x++) level.setBlock(new Pos(x, -60, 1), B.defaultState("minecraft:stone"), 18);
        level.setBlock(new Pos(0, -60, 0), B.defaultState(fluid), 3);
        for (int i = 1; i <= 2000; i++) {
            level.runScheduledTicks();
            if (B.is(level.getBlockState(new Pos(3, -60, 0)), fluid)) return i;
        }
        return -1;
    }

    @Test
    void liquidsFlowAtTheirSpeed() {
        assertEquals(15, flowTicks(null, "minecraft:water", false));
        assertEquals(6, flowTicks("liquids: {water-ticks: 2}\n", "minecraft:water", false));
        assertEquals(90, flowTicks(null, "minecraft:lava", false));
        assertEquals(15, flowTicks("liquids: {lava-ticks: 5}\n", "minecraft:lava", false));
        assertEquals(15, flowTicks("liquids: {lava-in-nether-ticks: 1, water-next-to-lava-ticks: 1}\n", "minecraft:water", false), "다른 값은 물에 영향이 없다");
        Level level = new Level("liquids: {water-next-to-lava-ticks: 40}\n");
        level.setBlock(new Pos(0, -59, 0), B.defaultState("minecraft:lava"), 18);
        level.setBlock(new Pos(1, -59, 0), B.defaultState("minecraft:water"), 3);
        for (int i = 0; i < 39; i++) level.runScheduledTicks();
        assertFalse(B.is(level.getBlockState(new Pos(1, -60, 0)), "minecraft:water"), "용암 옆의 물은 40틱 뒤에 처음 흐른다");
        level.runScheduledTicks();
        assertTrue(B.is(level.getBlockState(new Pos(1, -60, 0)), "minecraft:water"));
    }

    @Test
    void spawnerRunsEveryFewTicksAndKeepsItsRate() {
        for (var c : new Object[][] {{null, 40}, {"tick-rates: {mob-spawner: 4}\n", 40}, {"tick-rates: {mob-spawner: 0}\n", 100}}) {
            Level level = new Level((String) c[0]);
            var be = new SpawnerBlockEntity(SpawnerBlockEntityTest.POS, B.defaultState("minecraft:spawner"));
            be.load(SpawnerBlockEntityTest.tag(100, SpawnerBlockEntityTest.spawnData("minecraft:zombie", true), 4));
            for (int i = 0; i < 60; i++) be.tick(level);
            int left = be.spawner().spawnDelay();
            assertTrue(Math.abs(left - (int) c[1]) <= 4, c[0] + ": " + left);
        }
    }

    private static double pushed(String yaml, String type) {
        Level level = new Level(yaml);
        Entity e = Entities.create(level, type);
        e.moveTo(2.5, -60, 0.5, 0, 0);
        level.addFreshEntity(e);
        level.explode(null, 0.5, -60, 0.5, 4.0F, false, Explosion.BlockInteraction.KEEP);
        return Math.sqrt(e.vx() * e.vx() + e.vy() * e.vy() + e.vz() * e.vz());
    }

    @Test
    void explosionKnockbackPerVictim() {
        for (String type : new String[] {"minecraft:cow", "minecraft:tnt"}) {
            double normal = pushed(null, type);
            assertTrue(normal > 0.1);
            assertEquals(normal / 2, pushed("explosions: {knockback-percent: 50}\n", type), 1e-9);
            assertEquals(0, pushed("explosions: {by-mob: {\"*\": {knockback-percent: 0}}}\n", type));
            assertEquals(normal, pushed("explosions: {by-mob: {zombie: {knockback-percent: 0}}}\n", type), "다른 종류만 정하면 그대로");
        }
    }

    @Test
    void savedEntitiesAreCappedPerType() {
        Level level = new Level("entity-save-limit: {by-mob: {snowball: {max-per-chunk: 2}, pig: {max-per-chunk: 0}}}\n");
        var col = level.chunk(0, 0);
        col.entitiesLoaded(true);
        for (String type : new String[] {"snowball", "snowball", "snowball", "cow", "cow", "cow", "pig"}) {
            Entity e = Entities.create(level, "minecraft:" + type);
            e.moveTo(3.5, -59, 3.5, 0, 0);
            level.addFreshEntity(e);
        }
        var root = level.chunkEntitiesForSave(col, 0, 0, false);
        assertEquals(5, root.getList("Entities").size(), "눈덩이 2 + 소 3");
        assertEquals(7, level.entities().size(), "살아 있는 것은 건드리지 않는다");
        Level strict = new Level("entity-save-limit: {by-mob: {cow: {max-per-chunk: 1}}}\n");
        strict.loadChunkEntities(strict.chunk(0, 0), root);
        assertEquals(3, strict.entities().size(), "불러올 때도: 눈덩이 2 + 소 1");
        Level free = new Level("entity-save-limit: {enabled: false, by-mob: {cow: {max-per-chunk: 1}}}\n");
        free.loadChunkEntities(free.chunk(0, 0), root);
        assertEquals(5, free.entities().size());
    }
}
