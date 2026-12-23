package org.domi.furnace.server.block;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

/** 흐르는 물의 양이 바뀔 때의 이벤트: 취소하면 그대로, 바꾸면 그 상태를 놓는다. */
class FluidLevelChangeEventTest {

    static final class Lvl extends BlockPlacementTest.TestLevel {
        int answer = -1;
        int asked;
        @Override public GameEvents gameEvents() {
            return new GameEvents() {
                @Override public int fluidLevelChange(String d, Pos p, int state) {
                    asked++;
                    return answer;
                }
            };
        }
    }

    private static final Pos AT = new Pos(0, -60, 0);

    /** 원천이 없는 흐르는 물 — 틱에서 말라 없어진다. */
    private static void tick(Lvl l) {
        l.setBlock(AT, Fluids.createLegacyBlock(Fluids.flowing(true, 4, false)), 2);
        FluidTicker.tick(l, AT, Fluids.flowing(true, 4, false));
    }

    @Test
    void cancelKeepsTheWaterAndTheAnswerReplacesIt() {
        var l = new Lvl();
        tick(l);
        assertEquals(Fluids.createLegacyBlock(Fluids.flowing(true, 4, false)), l.getBlockState(AT));
        assertEquals(1, l.asked);
        l.answer = B.defaultState("minecraft:stone");
        tick(l);
        assertEquals(B.defaultState("minecraft:stone"), l.getBlockState(AT));
    }
}
