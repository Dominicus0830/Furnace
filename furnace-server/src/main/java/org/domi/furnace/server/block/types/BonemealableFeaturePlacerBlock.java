// 바닐라 BonemealableFeaturePlacerBlock: 이끼·창백한 이끼 블록. 위가 공기면 뼛가루로 블록 정의에 적힌 feature 를 놓는다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.BonemealableFeaturePlacerBlock")
public class BonemealableFeaturePlacerBlock extends BlockBehavior implements BonemealableBlock {

    private final String feature;

    public BonemealableFeaturePlacerBlock(int block) {
        super(block);
        this.feature = Blocks.get().params(block).get("feature").getAsString();
    }

    @Override
    public boolean isValidBonemealTarget(BlockLevel level, Pos pos, int state) { return B.isAir(level.getBlockState(pos.above())); }

    @Override
    public boolean isBonemealSuccess(BlockLevel level, RandomSource random, Pos pos, int state) { return true; }

    @Override
    public void performBonemeal(BlockLevel level, RandomSource random, Pos pos, int state) {
        org.domi.furnace.server.block.LevelFeature f = level.configuredFeature(feature);
        if (f != null && f.supported()) level.placeFeature(f, pos.above(), random);
    }
}
