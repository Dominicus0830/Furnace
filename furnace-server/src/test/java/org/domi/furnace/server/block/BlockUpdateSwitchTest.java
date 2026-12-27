// paper-global block-updates.disable-*: 켜면 그 블록은 이웃에 반응하지 않는다(리소스 팩 블록용). 끄면(기본) 바닐라.
package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Properties;
import org.domi.furnace.server.config.PaperSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockUpdateSwitchTest {

    @BeforeAll
    static void install() { BlockPlacementTest.install(); }

    @AfterEach
    void reset() { PaperSettings.install(PaperSettings.DEFAULT); }

    private static void disable(String key) {
        Properties p = new Properties();
        p.setProperty(key, "true");
        PaperSettings.install(PaperSettings.from(p));
    }

    private static int state(String name) { return BlockPlacementTest.B.defaultState("minecraft:" + name); }

    /** 소리 블록 아래에 유리를 놓은 뒤의 악기 상태(바닐라는 hat). */
    private static int noteOverGlass() {
        var level = new BlockPlacementTest.TestLevel();
        Pos pos = new Pos(1, -59, 1);
        level.setBlock(pos, state("note_block"), 3);
        level.setBlock(pos.below(), state("glass"), 3);
        return level.getBlockState(pos);
    }

    private static int mushroomPair() {
        var level = new BlockPlacementTest.TestLevel();
        Pos pos = new Pos(1, -59, 1);
        level.setBlock(pos, state("red_mushroom_block"), 3);
        level.setBlock(pos.above(), state("red_mushroom_block"), 3);
        return level.getBlockState(pos);
    }

    /** 받침 없는 후렴 줄기가 이웃이 바뀐 뒤 남는가. */
    private static int floatingChorus() {
        var level = new BlockPlacementTest.TestLevel();
        Pos pos = new Pos(1, -55, 1);
        level.setBlock(pos, state("chorus_plant"), 2);
        level.setBlock(pos.above(), state("stone"), 3);
        return level.getBlockState(pos);
    }

    @Test
    void noteBlock() {
        assertNotEquals(state("note_block"), noteOverGlass());
        disable(PaperSettings.NOTEBLOCK);
        assertEquals(state("note_block"), noteOverGlass());
    }

    @Test
    void mushroomBlock() {
        assertNotEquals(state("red_mushroom_block"), mushroomPair());
        disable(PaperSettings.MUSHROOM);
        assertEquals(state("red_mushroom_block"), mushroomPair());
    }

    @Test
    void chorusPlant() {
        var level = new BlockPlacementTest.TestLevel();
        Pos pos = new Pos(1, -55, 1);
        var chorus = org.domi.furnace.server.block.B.behavior(state("chorus_plant"));
        assertFalse(chorus.canSurvive(state("chorus_plant"), level, pos));
        disable(PaperSettings.CHORUS);
        assertTrue(chorus.canSurvive(state("chorus_plant"), level, pos));
        assertEquals(state("chorus_plant"), floatingChorus());
    }

    @Test
    void tripwire() {
        var level = new BlockPlacementTest.TestLevel();
        Pos pos = new Pos(1, -59, 1);
        level.setBlock(pos, state("tripwire"), 2);
        level.setBlock(pos.north(), state("tripwire"), 3);
        assertNotEquals(state("tripwire"), level.getBlockState(pos), "바닐라는 이웃 줄에 이어진다");
        disable(PaperSettings.TRIPWIRE);
        level.setBlock(pos, state("tripwire"), 2);
        level.setBlock(pos.south(), state("tripwire"), 3);
        assertEquals(state("tripwire"), level.getBlockState(pos));
    }
}
