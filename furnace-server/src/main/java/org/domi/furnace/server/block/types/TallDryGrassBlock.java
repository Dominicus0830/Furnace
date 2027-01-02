// 바닐라 TallDryGrassBlock: 키 큰 마른 풀. 뼛가루를 쓰면 옆 칸에 짧은 마른 풀이 난다(소리는 클라).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.TallDryGrassBlock")
public class TallDryGrassBlock extends DryVegetationBlock implements BonemealableBlock {

    public TallDryGrassBlock(int block) { super(block); }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) {
        return BonemealableBlock.hasSpreadableNeighbourPos(level, pos, B.defaultState("short_dry_grass"));
    }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        int grass = B.defaultState("short_dry_grass");
        Pos to = BonemealableBlock.findSpreadableNeighbourPos(level, random, pos, grass);
        if (to != null) level.setBlock(to, grass, 3);
    }
}
