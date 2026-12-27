// furnace.yml mob-spawning.monster-max-block-light · tick-rates.sensor-interval-percent · fishing · nether-roof.
package org.domi.furnace.server.entity.spawn;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Set;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.entity.Entities;
import org.domi.furnace.server.entity.Entity;
import org.domi.furnace.server.entity.FishingHook;
import org.domi.furnace.server.entity.Mob;
import org.domi.furnace.server.entity.ai.brain.MemoryModuleType;
import org.domi.furnace.server.entity.ai.brain.Sensor;
import org.domi.furnace.server.scene.SceneKit;
import org.domi.furnace.server.scene.SceneLevel;
import org.domi.furnace.server.world.DimensionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class MobRateSettingsTest {

    private static final class Level extends SceneLevel {
        GameValues game = GameValues.DEFAULT;
        int light;
        DimensionType type = DimensionType.OVERWORLD;

        Level() { super("mob-rate-settings", 2); }

        @Override public GameValues game() { return game; }
        @Override public int getBlockLight(Pos pos) { return light; }
        @Override public int getSkyLight(Pos pos) { return 0; }
        @Override public int getMaxLocalRawBrightness(Pos pos) { return light; }
        @Override public DimensionType dimensionType() { return type; }
    }

    private Level level;

    @BeforeEach
    void setUp() {
        SceneKit.install();
        level = new Level();
    }

    /** 300번 물어 어두운 곳으로 친 수. */
    private int dark(String mob, int light) {
        level.light = light;
        RandomSource rnd = RandomSource.create(1);
        int n = 0;
        for (int i = 0; i < 300; i++) if (SpawnPlacements.darkEnough(mob, level, new Pos(0, SceneLevel.FLOOR_Y, 0), rnd)) n++;
        return n;
    }

    @Test
    void monsterBlockLightLimit() {
        assertEquals(300, dark("minecraft:zombie", 0));
        assertEquals(0, dark("minecraft:zombie", 1), "1.18 부터 블록 빛 0 에서만");
        level.game = GameTest.values("mob-spawning: {monster-max-block-light: 15, by-mob: {creeper: {monster-max-block-light: 3}}}\n");
        assertTrue(dark("minecraft:zombie", 4) > 50, "빛 0~7 무작위 검사만 남는다");
        assertEquals(0, dark("minecraft:zombie", 8));
        assertTrue(dark("minecraft:creeper", 3) > 50);
        assertEquals(0, dark("minecraft:creeper", 4));
    }

    private static final class Counting extends Sensor<Mob> {
        int runs;

        Counting() { super(20); }

        @Override protected void doTick(ChunkLevel level, Mob entity) { runs++; }

        @Override public Set<MemoryModuleType<?>> requires() { return Set.of(); }
    }

    private int scans(String yaml) {
        if (yaml != null) level.game = GameTest.values(yaml);
        Mob goat = (Mob) Entities.create(level, "minecraft:goat");
        Counting s = new Counting();
        for (int i = 0; i < 420; i++) s.tick(level, goat);
        return s.runs;
    }

    @Test
    void sensorInterval() {
        assertEquals(21, scans(null), 1);
        assertEquals(42, scans("tick-rates: {sensor-interval-percent: 50}\n"), 2);
        assertEquals(5, scans("tick-rates: {by-mob: {goat: {sensor-interval-percent: 500}}}\n"), 1);
        assertEquals(21, scans("tick-rates: {by-mob: {frog: {sensor-interval-percent: 500}}}\n"), 1);
    }

    @Test
    void fishingTimes() {
        FishingHook hook = new FishingHook(level, level.nextEntityId());
        assertArrayEquals(new int[] {100, 600, 20, 80}, new int[] {hook.minWaitTime(), hook.maxWaitTime(), hook.minLureTime(), hook.maxLureTime()});
        level.game = GameTest.values("fishing: {min-wait-ticks: 1s, max-wait-ticks: 40, min-approach-ticks: 5, max-approach-ticks: 6}\n");
        hook = new FishingHook(level, level.nextEntityId());
        assertArrayEquals(new int[] {20, 40, 5, 6}, new int[] {hook.minWaitTime(), hook.maxWaitTime(), hook.minLureTime(), hook.maxLureTime()});
    }

    @Test
    void netherRoofDamagesFromTheHeight() {
        level.game = GameTest.values("nether-roof: {damage-from-height: 128}\n");
        assertFalse(gone(130), "천장 없는 월드");
        level.type = DimensionType.NETHER;
        assertTrue(gone(130));
        assertFalse(gone(127));
        level.game = GameValues.DEFAULT;
        assertFalse(gone(130));
    }

    private boolean gone(double y) {
        Entity e = Entities.create(level, "minecraft:snowball");
        e.moveTo(0.5, y, 0.5, 0, 0);
        e.checkBelowWorld();
        return e.isRemoved();
    }
}
