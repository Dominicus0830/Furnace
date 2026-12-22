// 틱만 받는 사용자 블록의 블록 엔티티(아이템 칸 없음).
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.CustomBlockLogic;
import org.domi.furnace.server.block.Pos;

public final class CustomTickingBlockEntity extends BlockEntity implements CustomBlockEntity {

    private final CustomBlockLogic logic;

    public CustomTickingBlockEntity(Pos pos, int state, CustomBlockLogic logic) {
        super(TYPE, pos, state);
        this.logic = logic;
    }

    @Override public CustomBlockLogic logic() { return logic; }

    @Override public boolean isValid(int state) { return state == blockState; }

    @Override public boolean ticking() { return logic.ticking(); }

    @Override public void tick(BlockLevel level) { logic.blockTick(level, pos); }
}
