// 바닐라 LiquidBlock: 물·용암 블록. level 0 = 원천, 1~7 = 흐름(양 8-level), 8 이상 = 떨어지는 흐름.
// 놓이거나 이웃이 바뀌면 용암·물이 만나 흑요석·조약돌·현무암이 되는지 보고 유체 틱을 건다. 흐름 계산은 FluidTicker.
// 충돌 모양은 보통 비었지만, 그 유체 위에 설 수 있는 엔티티(스트라이더 — 용암)가 원천 반 칸 높이 위에 있으면 STABLE_SHAPE(아래 반 칸).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.CollisionContext;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Orientation;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.block.Shape;
import org.domi.furnace.server.config.game.GameKeys;

@VanillaPort("net.minecraft.world.level.block.LiquidBlock")
public class LiquidBlock extends BlockBehavior {

    private static final Prop LEVEL = B.prop("level");
    /** POSSIBLE_FLOW_DIRECTIONS. */
    private static final int[] FLOW_DIRS = {Dir.DOWN, Dir.SOUTH, Dir.NORTH, Dir.EAST, Dir.WEST};
    private static final int SOUL_SOIL = B.id("soul_soil"), BLUE_ICE = B.id("blue_ice"), OBSIDIAN = B.id("obsidian"),
            COBBLESTONE = B.id("cobblestone"), BASALT = B.id("basalt"), WATER = B.id("water");
    private final boolean water;

    public LiquidBlock(int block) {
        super(block);
        this.water = block == WATER;
    }

    /** STABLE_SHAPE = Block.box(0, 0, 0, 16, 8, 16) — Shapes.box 격자(1/2)까지 같게. */
    public static final Shape STABLE_SHAPE = Shape.box(0.0, 0.0, 0.0, 1.0, 0.5, 1.0);

    /**
     * getCollisionShape: alwaysCollideWithFluid 면 꽉 찬 칸. 아니면 isAbove(STABLE_SHAPE, pos, true) && level == 0
     * && canStandOnFluid(위 칸 유체, 이 칸 유체) → STABLE_SHAPE, 아니면 빈 모양.
     * 조건은 부수 효과가 없어 순서를 바꿔도 결과가 같다 — 거의 언제나 거짓인 "설 수 있는 유체인가"를 먼저 본다(위 칸 읽기를 아낀다).
     */
    @Override
    public Shape getCollisionShape(int state, BlockLevel level, Pos pos, CollisionContext ctx) {
        if (ctx.collidesWithFluids()) return Shape.BLOCK;
        if (!ctx.standsOnAnyFluid() || LEVEL.intValue(state) != 0 || !ctx.isAbove(0.5, pos, true)) return Shape.EMPTY;
        return ctx.canStandOnFluid(level.getFluidState(pos.above()), getFluidState(state)) ? STABLE_SHAPE : Shape.EMPTY;
    }

    @Override
    public int getFluidState(int state) {
        int level = LEVEL.intValue(state);
        if (level == 0) return water ? Fluids.WATER_SOURCE : Fluids.LAVA_SOURCE;
        if (level < 8) return Fluids.flowing(water, 8 - level, false);
        return Fluids.flowing(water, 8, true);
    }

    @Override
    public boolean isRandomlyTicking(int state) { return !water; }   // 용암만(LavaFluid.isRandomlyTicking)

    @Override
    public void randomTick(int state, BlockLevel level, Pos pos, RandomSource random) {
        // FluidState.randomTick — 청크 틱도 유체 무작위 틱을 따로 부르므로 용암은 한 번 뽑히면 두 번 돈다(바닐라 그대로).
        org.domi.furnace.server.block.FluidTicker.randomTick(level, pos, getFluidState(state), random);
    }

    /** 옆에 용암이 있는 물은 따로 정한 값(Paper water-over-lava-flow-speed). */
    private int tickDelay(BlockLevel level, Pos pos) {
        if (water) {
            int n = level.game().i(GameKeys.WATER_BY_LAVA_TICKS);
            if (n >= 0) for (int d : Dir.HORIZONTAL) if (Fluids.isLava(level.getFluidState(pos.relative(d)))) return n;
        }
        return Fluids.tickDelay(level, water);
    }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (shouldSpreadLiquid(level, pos, state)) level.scheduleFluidTick(pos, Fluids.type(getFluidState(state)), tickDelay(level, pos));
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        if (Fluids.isSource(getFluidState(state)) || Fluids.isSource(B.fluid(neighborState))) {
            level.scheduleFluidTick(pos, Fluids.type(getFluidState(state)), tickDelay(level, pos));
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {
        if (shouldSpreadLiquid(level, pos, state)) level.scheduleFluidTick(pos, Fluids.type(getFluidState(state)), tickDelay(level, pos));
    }

    /** shouldSpreadLiquid: 용암이 물을 만나면 흑요석(원천)·조약돌, 영혼 흙 위에서 푸른 얼음을 만나면 현무암. */
    private boolean shouldSpreadLiquid(BlockLevel level, Pos pos, int state) {
        if (!water) {
            boolean soulSoil = B.is(level.getBlockState(pos.below()), SOUL_SOIL);
            for (int d : FLOW_DIRS) {
                Pos n = pos.relative(Dir.opposite(d));
                if (Fluids.isWater(level.getFluidState(n))) {
                    int b = Fluids.isSource(level.getFluidState(pos)) ? OBSIDIAN : COBBLESTONE;
                    if (B.form(level, pos, B.defaultState(b), 3)) fizz(level, pos);   // 플러그인 BlockFormEvent
                    return false;
                }
                if (soulSoil && B.is(level.getBlockState(n), BLUE_ICE)) {
                    if (B.form(level, pos, B.defaultState(BASALT), 3)) fizz(level, pos);   // 플러그인 BlockFormEvent
                    return false;
                }
            }
        }
        return true;
    }

    private static void fizz(BlockLevel level, Pos pos) { level.levelEvent(null, 1501, pos, 0); }
}
