// 바닐라 MossyCarpetBlock(1.21.3): 창백한 이끼 양탄자. 바닥 칸(bottom)과, 옆 벽을 타고 위 칸까지 자라는 면(low/tall). 모양은 추출 표를 쓴다.
package org.domi.furnace.server.block.types;

import java.util.function.BooleanSupplier;
import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.MossyCarpetBlock")
public class MossyCarpetBlock extends BlockBehavior implements BonemealableBlock {

    private static final Prop BASE = B.prop("bottom");
    private static final String NONE = "none", LOW = "low", TALL = "tall";

    public MossyCarpetBlock(int block) { super(block); }

    private static Prop face(int dir) { return B.prop(Dir.NAME[dir]); }

    private static boolean canSupportAtFace(BlockLevel level, Pos pos, int dir) {
        Pos at = pos.relative(dir);
        return MultifaceBlock.canAttachTo(level, dir, at, level.getBlockState(at));
    }

    @Override
    public boolean canSurvive(int state, BlockLevel level, Pos pos) {
        int below = level.getBlockState(pos.below());
        return BASE.is(state) ? !B.isAir(below) : isThis(below) && BASE.is(below);
    }

    private static boolean hasFaces(int state) {
        if (BASE.is(state)) return true;
        for (int dir : Dir.HORIZONTAL) if (!face(dir).valueName(state).equals(NONE)) return true;
        return false;
    }

    private int getUpdatedState(int state, BlockLevel level, Pos pos, boolean grow) {
        int above = -1, below = -1;
        grow |= BASE.is(state);
        for (int dir : Dir.HORIZONTAL) {
            Prop side = face(dir);
            String value = canSupportAtFace(level, pos, dir) ? (grow ? LOW : side.valueName(state)) : NONE;
            if (value.equals(LOW)) {
                if (above < 0) above = level.getBlockState(pos.above());
                if (isThis(above) && !side.valueName(above).equals(NONE) && !BASE.is(above)) value = TALL;
                if (!BASE.is(state)) {
                    if (below < 0) below = level.getBlockState(pos.below());
                    if (isThis(below) && side.valueName(below).equals(NONE)) value = NONE;
                }
            }
            state = side.with(state, value);
        }
        return state;
    }

    /** createTopperWithSideChance: 위 칸에 덧자랄 면이 있으면 그 상태, 없으면 공기. 면마다 keep 을 물어(난수) 지운다. */
    private int createTopper(BlockLevel level, Pos pos, BooleanSupplier keep) {
        int above = level.getBlockState(pos.above());
        boolean carpet = isThis(above);
        if ((!carpet || !BASE.is(above)) && (carpet || INFO.replaceable(above))) {
            int state = getUpdatedState(BASE.with(defaultState(), false), level, pos.above(), true);
            for (int dir : Dir.HORIZONTAL) {
                Prop side = face(dir);
                if (!side.valueName(state).equals(NONE) && !keep.getAsBoolean()) state = side.with(state, NONE);
            }
            return hasFaces(state) && state != above ? state : B.defaultState("minecraft:air");
        }
        return B.defaultState("minecraft:air");
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) { return getUpdatedState(defaultState(), ctx.level(), ctx.clickedPos(), true); }

    @Override
    public void setPlacedBy(BlockLevel level, Pos pos, int state, BlockActor placer, ItemStack stack) {
        int topper = createTopper(level, pos, level.random()::nextBoolean);
        if (!B.isAir(topper)) level.setBlock(pos.above(), topper, 3);
    }

    /** placeAt: 지형 장식이 놓는 바닥 양탄자와 덧자란 면. keep 은 난수의 nextBoolean. */
    public void placeAt(BlockLevel level, Pos pos, BooleanSupplier keep, int flags) {
        int base = getUpdatedState(defaultState(), level, pos, true);
        level.setBlock(pos, base, flags);
        int topper = createTopper(level, pos, keep);
        if (!B.isAir(topper)) {
            level.setBlock(pos.above(), topper, flags);
            level.setBlock(pos, getUpdatedState(base, level, pos, true), flags);   // 덧자란 면에 맞춰 바닥을 다시 정한다
        }
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        if (!canSurvive(state, level, pos)) return B.defaultState("minecraft:air");
        int updated = getUpdatedState(state, level, pos, false);
        return !hasFaces(updated) ? B.defaultState("minecraft:air") : updated;
    }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) {
        return BASE.is(state) && !B.isAir(createTopper(level, pos, () -> true));
    }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) {
        return true;
    }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        int topper = createTopper(level, pos, () -> true);
        if (!B.isAir(topper)) level.setBlock(pos.above(), topper, 3);
    }
}
