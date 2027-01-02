// 바닐라 BushBlock: 덤불. 흙류 위에서 살고 뼛가루를 쓰면 옆 칸으로 퍼진다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.BushBlock")
public class BushBlock extends VegetationBlock implements BonemealableBlock {

    public BushBlock(int block) { super(block); }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) { return BonemealableBlock.hasSpreadableNeighbourPos(level, pos, state); }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        Pos to = BonemealableBlock.findSpreadableNeighbourPos(level, random, pos, state);
        if (to != null) level.setBlock(to, defaultState(), 3);
    }
}
