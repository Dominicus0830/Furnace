// 바닐라 PaleMossDecorator(1.21.3): 창백한 참나무 아래 땅에 창백한 이끼를 깔고, 줄기·잎에 늘어지는 이끼와 이끼 양탄자를 단다.
package org.domi.furnace.server.world.gen.feature.decorator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockBehaviors;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.types.MossyCarpetBlock;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.BlockSurvival;
import org.domi.furnace.server.world.gen.feature.ConfiguredFeature;
import org.domi.furnace.server.world.gen.feature.TreeFeature;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.treedecorators.PaleMossDecorator")
public record PaleMossDecorator(float leavesProbability, float trunkProbability, float groundProbability, ConfiguredFeature ground)
        implements TreeDecorator {

    @Override
    public void place(Context context) {
        WorldgenRandom random = context.random();
        List<BlockPos> shuffled = new ArrayList<>(context.logs());
        for (int j = shuffled.size(); j > 1; j--) Collections.swap(shuffled, j - 1, random.nextInt(j));   // Util.shuffledCopy
        if (shuffled.isEmpty()) return;
        BlockPos lowest = shuffled.get(0);
        for (BlockPos pos : shuffled) if (pos.y() < lowest.y()) lowest = pos;
        if (random.nextFloat() < groundProbability) ground.place(context.view(), random, lowest.x(), lowest.y() + 1, lowest.z());

        for (BlockPos log : context.logs()) {
            if (random.nextFloat() < trunkProbability) {
                BlockPos below = new BlockPos(log.x(), log.y() - 1, log.z());
                if (context.checkBlock(below, TreeFeature::isAir)) addMossHanger(below, context);
            }
            if (random.nextFloat() < trunkProbability) {
                BlockPos above = new BlockPos(log.x(), log.y() + 1, log.z());
                if (context.checkBlock(above, TreeFeature::isAir)) {
                    ((MossyCarpetBlock) BlockBehaviors.of(B.defaultState("minecraft:pale_moss_carpet")))
                            .placeAt(BlockSurvival.writableLevel(context.view()), new Pos(above.x(), above.y(), above.z()), random::nextBoolean, 3);
                }
            }
        }
        for (BlockPos leaf : context.leaves()) {
            if (random.nextFloat() < leavesProbability) {
                BlockPos below = new BlockPos(leaf.x(), leaf.y() - 1, leaf.z());
                if (context.checkBlock(below, TreeFeature::isAir)) addMossHanger(below, context);
            }
        }
    }

    private static void addMossHanger(BlockPos pos, Context context) {
        int moss = B.defaultState("minecraft:pale_hanging_moss");
        Prop tip = B.prop("tip");
        while (context.checkBlock(new BlockPos(pos.x(), pos.y() - 1, pos.z()), TreeFeature::isAir) && !(context.random().nextFloat() < 0.5F)) {
            context.setBlock(pos, tip.with(moss, false));
            pos = new BlockPos(pos.x(), pos.y() - 1, pos.z());
        }
        context.setBlock(pos, tip.with(moss, true));
    }
}
