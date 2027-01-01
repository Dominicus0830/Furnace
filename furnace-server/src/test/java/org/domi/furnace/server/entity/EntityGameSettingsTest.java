// furnace.yml 의 활성 범위·보이는 거리·합치기·밀기: 월드별·종류별 값, furnace.properties 를 이어받는 것, 도는 중 바꾸기.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Properties;
import org.domi.furnace.server.config.EntityActivationSettings;
import org.domi.furnace.server.config.EntityHandleSettings;
import org.domi.furnace.server.config.game.GameTest;
import org.domi.furnace.server.config.game.GameValues;
import org.domi.furnace.server.scene.SceneKit;
import org.domi.furnace.server.scene.SceneLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EntityGameSettingsTest {

    private static final class Level extends SceneLevel {
        GameValues game = GameValues.DEFAULT;

        Level() { super("entity-settings-test", 6); }

        @Override public GameValues game() { return game; }
    }

    private Level level;

    @BeforeEach
    void setUp() {
        SceneKit.install();
        level = new Level();
        SceneKit.addPlayer(level, "A", 0.5, SceneLevel.FLOOR_Y, 0.5);
    }

    private Entity spawn(String type, double x) {
        Entity e = Entities.create(level, type);
        e.moveTo(x, SceneLevel.FLOOR_Y, 0.5, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    private static Properties props(String... kv) {
        Properties p = new Properties();
        for (int i = 0; i < kv.length; i += 2) p.setProperty(kv[i], kv[i + 1]);
        return p;
    }

    @Test
    void unsetGroupsKeepTheServerSettings() {
        assertSame(EntityHandleSettings.current(), GameTest.values("hoppers: {transfer-ticks: 4}\n").handles());
        assertSame(EntityActivationSettings.current(), GameTest.values("").activation());
    }

    @Test
    void yamlLaysOverFurnaceProperties() {
        var p = props("merge-radius.item", "4", "collisions.max-entity-collisions", "2", "entity-tracking-range.animals", "70", "entity-activation-range.monsters", "20");
        var g = GameTest.values("merge-radius: {exp: 1.5}\nentity-activation-range: {animals: 10}\n", p);
        assertEquals(1.5, g.handles().expMerge());
        assertEquals(4, g.handles().itemMerge(), "furnace.properties 의 다른 값은 그대로");
        assertEquals(2, g.handles().maxEntityCollisions());
        assertEquals(70, g.handles().trackAnimals());
        assertEquals(EntityHandleSettings.DEFAULT.trackMonsters(), g.handles().trackMonsters());
        assertEquals(10, g.activation().animals());
        assertEquals(20, g.activation().monsters());
        var off = GameTest.values("collisions: {enabled: false}\nentity-activation-range: {enabled: false}\n", p);
        assertEquals(EntityHandleSettings.DEFAULT.maxEntityCollisions(), off.handles().maxEntityCollisions(), "꺼진 묶음은 기본값");
        assertFalse(off.activation().enabled(), "이 묶음의 enabled 는 기능 스위치");
    }

    @Test
    void activationRangePerMob() {
        level.game = GameTest.values("entity-activation-range: {enabled: true, by-mob: {cow: {range: 60}, zombie: {range: 5}, pig: {range: 0}}}\n");
        Entity cow = spawn("minecraft:cow", 55.5), sheep = spawn("minecraft:sheep", 55.5), zombie = spawn("minecraft:zombie", 12.5), skeleton = spawn("minecraft:skeleton", 12.5);
        Entity pig = spawn("minecraft:pig", 85.5);
        level.gameTime = 1000;
        level.activateEntities(level.players);
        assertTrue(EntityActivation.isMarkedActive(cow));
        assertFalse(EntityActivation.isMarkedActive(sheep), "다른 동물은 32");
        assertFalse(EntityActivation.isMarkedActive(zombie));
        assertTrue(EntityActivation.isMarkedActive(skeleton));
        pig.tickCount = 1000;
        assertTrue(EntityActivation.checkIfActive(pig, level.activation()), "0 = 늘 움직임");
    }

    @Test
    void trackingRangeFollowsSettingsWhileRunning() {
        Entity cow = spawn("minecraft:cow", 20.5), zombie = spawn("minecraft:zombie", 20.5);
        level.followTrackingSettings();
        int before = zombie.tracker.range();
        level.game = GameTest.values("entity-tracking-range: {enabled: true, by-mob: {cow: {range: 10}}}\n");
        level.followTrackingSettings();
        assertEquals(10, cow.tracker.range());
        assertEquals(EntityHandleSettings.DEFAULT.trackMonsters(), zombie.tracker.range());
        assertTrue(cow.tracker.viewersSnapshot().isEmpty(), "거리 밖이 되면 바로 사라진다");
        assertEquals(1, zombie.tracker.viewersSnapshot().size());
        level.game = GameTest.values("entity-tracking-range: {by-mob: {cow: {range: 0}}}\n");
        level.followTrackingSettings();
        assertNull(cow.tracker);
        level.game = GameValues.DEFAULT;
        level.followTrackingSettings();
        assertEquals(1, cow.tracker.viewersSnapshot().size(), "되돌리면 다시 보인다");
        assertEquals(before, zombie.tracker.range());
    }

    @Test
    void onlyPlayersCollideStopsMobPushing() {
        Entity a = spawn("minecraft:cow", 0.5), b = spawn("minecraft:cow", 0.8);
        a.push(b);
        assertTrue(b.vx() > 0, "기본은 서로 민다");
        level.game = GameTest.values("collisions: {only-players-collide: true}\n");
        Entity c = spawn("minecraft:cow", 4.5), d = spawn("minecraft:cow", 4.8);
        c.push(d);
        assertEquals(0, d.vx());
    }

    @Test
    void verticalTrackingRangeIsOffByDefaultAndPerKind() {
        assertEquals(-1, spawn("minecraft:cow", 2.5).tracker.verticalRange());
        level.game = GameTest.values("entity-tracking-range: {y-enabled: true, y-animals: 5, y-monsters: 9}\n");
        assertEquals(5, spawn("minecraft:cow", 3.5).tracker.verticalRange());
        assertEquals(9, spawn("minecraft:zombie", 4.5).tracker.verticalRange());
        assertEquals(-1, spawn("minecraft:armor_stand", 5.5).tracker.verticalRange());
    }

    @Test
    void tntAboveTheHeightLimitIsRemoved() {
        level.game = GameTest.values("fixes: {tnt-entity-height-nerf: " + (SceneLevel.FLOOR_Y - 1) + "}\n");
        Entity tnt = spawn("minecraft:tnt", 0.5);
        tnt.tick();
        assertTrue(tnt.isRemoved());
    }
}
