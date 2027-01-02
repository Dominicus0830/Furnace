// 바닐라 ShortDryGrassBlock: 짧은 마른 풀. 뼛가루를 쓰면 키 큰 마른 풀이 된다(소리는 클라).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.ShortDryGrassBlock")
public class ShortDryGrassBlock extends DryVegetationBlock implements BonemealableBlock {

    public ShortDryGrassBlock(int block) { super(block); }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) { return true; }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        level.setBlock(pos, B.defaultState("tall_dry_grass"), 3);
    }
}
