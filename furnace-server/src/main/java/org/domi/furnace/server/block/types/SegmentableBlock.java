// 바닐라 SegmentableBlock: 한 칸에 조각을 1~4개 쌓는 블록(꽃잎·들꽃·낙엽)의 놓기 규칙.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Prop;

final class SegmentableBlock {
    private SegmentableBlock() {}

    static boolean canBeReplaced(int state, PlaceContext ctx, int block, Prop amount) {
        return !ctx.isSecondaryUseActive() && ctx.holding(block) && amount.intValue(state) < 4;
    }

    static int getStateForPlacement(PlaceContext ctx, int block, int defaultState, Prop amount, Prop facing) {
        int s = ctx.level().getBlockState(ctx.clickedPos());
        return B.is(s, block) ? amount.withInt(s, Math.min(4, amount.intValue(s) + 1))
                : facing.with(defaultState, Dir.NAME[Dir.opposite(ctx.horizontalDirection())]);
    }
}
