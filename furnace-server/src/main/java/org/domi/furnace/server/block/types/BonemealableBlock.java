// 바닐라 BonemealableBlock: 뼛가루를 쓸 수 있는 블록(뼛가루 아이템 동작이 부른다).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.BonemealableBlock")
public interface BonemealableBlock {

    boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state);

    boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state);

    void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state);

    /** hasSpreadableNeighbourPos: 옆 네 칸 중 비어 있고 state 가 살 수 있는 칸이 있는가. */
    static boolean hasSpreadableNeighbourPos(BlockLevel level, Pos pos, int state) {
        for (int dir : Dir.HORIZONTAL) if (spreadable(level, pos.relative(dir), state)) return true;
        return false;
    }

    /** findSpreadableNeighbourPos: 네 방향을 섞어(Util.shuffledCopy) 처음 맞는 칸. 없으면 null. */
    static Pos findSpreadableNeighbourPos(BlockLevel level, RandomSource random, Pos pos, int state) {
        int[] dirs = Dir.HORIZONTAL.clone();
        for (int i = dirs.length; i > 1; i--) {
            int j = random.nextInt(i);
            int t = dirs[i - 1];
            dirs[i - 1] = dirs[j];
            dirs[j] = t;
        }
        for (int dir : dirs) {
            Pos to = pos.relative(dir);
            if (spreadable(level, to, state)) return to;
        }
        return null;
    }

    private static boolean spreadable(BlockLevel level, Pos pos, int state) {
        return B.isAir(level.getBlockState(pos)) && B.behavior(state).canSurvive(state, level, pos);
    }
}
