// 끝 드래곤 알 생성(Paper DragonEggFormEvent): 처음 잡으면 불리고 취소할 수 있다, 이미 잡은 적이 있으면 취소된 채 불려 처리기가 풀어야 놓는다.
package org.domi.furnace.server.entity;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.plugin.GameEvents;
import org.junit.jupiter.api.Test;

class DragonEggFormEventTest {

    private static boolean egg(DimensionTestLevel level) {
        return B.is(level.getBlockState(new Pos(0, level.getMotionBlockingHeight(0, 0) - 1, 0)), "minecraft:dragon_egg");
    }

    private static EndDragonFight fight(DimensionTestLevel level) {
        var fight = new EndDragonFight(level, 0L, new Pos(0, 0, 0));
        fight.skipArenaLoadedCheck();
        level.setDragonFight(fight);
        return fight;
    }

    @Test
    void firstKillFiresUncancelledAndHandlerCanCancel() {
        var level = new DimensionTestLevel("minecraft:the_end");
        List<Boolean> pre = new ArrayList<>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean wantsDragonEggForm() { return true; }
            @Override public boolean dragonEggForm(String d, Pos p, int old, int now, boolean preCancelled) { pre.add(preCancelled); return allow[0]; }
        };
        var fight = fight(level);
        fight.setDragonKilled(fight.createNewDragon());
        assertEquals(List.of(false), pre, "처음 잡을 때는 취소 안 된 채");
        assertFalse(egg(level), "처리기가 취소했으니 알이 없다");
    }

    @Test
    void secondKillComesPreCancelledAndNeedsHandlerToUncancel() {
        var level = new DimensionTestLevel("minecraft:the_end");
        List<Boolean> pre = new ArrayList<>();
        boolean[] allow = {false};
        level.events = new GameEvents() {
            @Override public boolean wantsDragonEggForm() { return true; }
            @Override public boolean dragonEggForm(String d, Pos p, int old, int now, boolean preCancelled) { pre.add(preCancelled); return allow[0] || !preCancelled; }
        };
        var fight = fight(level);
        fight.setPreviouslyKilled(true);
        fight.setDragonKilled(fight.createNewDragon());
        assertEquals(List.of(true), pre, "이미 잡았으면 취소된 채");
        assertFalse(egg(level));
    }

    @Test
    void secondKillWithoutHandlersPlacesNothing() {
        var level = new DimensionTestLevel("minecraft:the_end");
        var fight = fight(level);
        fight.setPreviouslyKilled(true);
        fight.setDragonKilled(fight.createNewDragon());
        assertFalse(egg(level));
    }
}
