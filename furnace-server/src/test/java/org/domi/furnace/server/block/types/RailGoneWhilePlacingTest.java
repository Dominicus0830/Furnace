// 받침 없는 자리에 놓은 레일은 그 자리에서 사라진다. 그때 옆 레일이 없는 레일 쪽으로 방향을 틀지 않아야 한다(Paper 1.21.1 실서버와 같음).
package org.domi.furnace.server.block.types;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.junit.jupiter.api.Test;

class RailGoneWhilePlacingTest {

    private static final Prop SHAPE = B.prop("shape");
    private final PoweredRailSignalParityTest.Lvl level = new PoweredRailSignalParityTest.Lvl();
    private final Pos first = new Pos(4, 100, 4), second = first.east();

    private void rail(Pos pos, String below) {
        level.put(pos.below(), B.defaultState(below));
        level.setBlock(pos, B.defaultState("powered_rail"), 3);
    }

    @Test
    void railWithoutSupportDoesNotTurnItsNeighbour() {
        rail(first, "stone");
        rail(second, "chest");
        assertEquals(B.defaultState("air"), level.getBlockState(second));
        assertEquals("north_south", SHAPE.valueName(level.getBlockState(first)));
    }

    @Test
    void supportedRailStillTurnsItsNeighbour() {
        rail(first, "stone");
        rail(second, "stone");
        assertEquals("east_west", SHAPE.valueName(level.getBlockState(second)));
        assertEquals("east_west", SHAPE.valueName(level.getBlockState(first)));
    }
}
