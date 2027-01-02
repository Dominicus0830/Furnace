// 바닐라 BubbleColumnBlock: 거품 기둥(언제나 물 원천). 아래가 영혼 모래면 위로(drag=false), 마그마면 아래로(drag=true) 끈다.
// 아래부터 물 원천이 이어지는 동안 위로 기둥을 세운다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.net.protocol.play.ParticleOptions;

@VanillaPort("net.minecraft.world.level.block.BubbleColumnBlock")
public class BubbleColumnBlock extends BlockBehavior {

    private static final Prop DRAG = B.prop("drag");
    private static final int BUBBLE_COLUMN = B.id("bubble_column"), WATER = B.id("water"), SOUL_SAND = B.id("soul_sand"),
            MAGMA_BLOCK = B.id("magma_block");

    public BubbleColumnBlock(int block) { super(block); }

    /** entityInside: 위 칸에 충돌 모양도 유체도 없으면 수면 튕김(입자는 엔티티 쪽에서 보낸다), 아니면 기둥 안에서 끌림. */
    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {
        boolean drag = DRAG.is(state);
        if (isSurface(level, pos)) {
            entity.onAboveBubbleCol(drag, level, pos);
        } else {
            entity.onInsideBubbleColumn(drag);
        }
    }

    /** 수면인가: 위 칸의 충돌 모양과 유체가 모두 비었다. */
    public static boolean isSurface(BlockLevel level, Pos pos) {
        Pos up = pos.above();
        int above = level.getBlockState(up);
        return B.behavior(above).getCollisionShape(above, level, up, org.domi.furnace.server.block.CollisionContext.EMPTY).isEmpty() && Fluids.isEmpty(level.getFluidState(up));
    }

    /** 바닐라 sendBubbleColumnParticles: 수면 칸에 SPLASH·BUBBLE 을 두 번씩. 자리 난수는 레벨 난수(x, z 순서). */
    public static void sendSurfaceParticles(BlockLevel level, Pos pos) {
        RandomSource random = level.random();
        for (int i = 0; i < 2; i++) {
            level.sendParticles(ParticleOptions.simple("splash"), pos.x() + random.nextDouble(), pos.y() + 1, pos.z() + random.nextDouble(), 1, 0.0, 0.0, 0.0, 1.0);
            level.sendParticles(ParticleOptions.simple("bubble"), pos.x() + random.nextDouble(), pos.y() + 1, pos.z() + random.nextDouble(), 1, 0.0, 0.01, 0.0, 0.2);
        }
    }

    /** onAboveBubbleCol 의 새 세로 속도. */
    public static double aboveVy(boolean down, double vy) { return down ? Math.max(-0.9, vy - 0.03) : Math.min(1.8, vy + 0.1); }

    /** onInsideBubbleColumn 의 새 세로 속도. */
    public static double insideVy(boolean down, double vy) { return down ? Math.max(-0.3, vy - 0.03) : Math.min(0.7, vy + 0.06); }

    public static boolean isDrag(int state) { return DRAG.is(state); }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        updateColumn(level, pos, state, level.getBlockState(pos.below()));
    }

    @Override
    public int getFluidState(int state) { return Fluids.WATER_SOURCE; }

    /** updateColumn(level, pos, belowState): 그 칸부터 위로. */
    public static void updateColumn(BlockLevel level, Pos pos, int belowState) { updateColumn(level, pos, level.getBlockState(pos), belowState); }

    public static void updateColumn(BlockLevel level, Pos pos, int state, int belowState) {
        if (!canExistIn(state)) return;
        int s = columnState(belowState);
        level.setBlock(pos, s, 2);
        Pos m = pos.above();
        while (canExistIn(level.getBlockState(m))) {
            if (!level.setBlock(m, s, 2)) return;
            m = m.above();
        }
    }

    private static boolean canExistIn(int state) {
        if (B.is(state, BUBBLE_COLUMN)) return true;
        int f = B.fluid(state);
        return B.is(state, WATER) && Fluids.amount(f) >= 8 && Fluids.isSource(f);
    }

    private static int columnState(int below) {
        if (B.is(below, BUBBLE_COLUMN)) return below;
        if (B.is(below, SOUL_SAND)) return DRAG.with(B.defaultState(BUBBLE_COLUMN), false);
        return B.is(below, MAGMA_BLOCK) ? DRAG.with(B.defaultState(BUBBLE_COLUMN), true) : B.defaultState(WATER);
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        level.scheduleFluidTick(pos, Fluids.T_WATER, Fluids.tickDelay(level, true));
        if (!canSurvive(state, level, pos) || dir == Dir.DOWN
                || dir == Dir.UP && !B.is(neighborState, BUBBLE_COLUMN) && canExistIn(neighborState)) {
            level.scheduleTick(pos, block, 5);
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public boolean canSurvive(int state, BlockLevel level, Pos pos) {
        int below = level.getBlockState(pos.below());
        return B.is(below, BUBBLE_COLUMN) || B.is(below, MAGMA_BLOCK) || B.is(below, SOUL_SAND);
    }
}
