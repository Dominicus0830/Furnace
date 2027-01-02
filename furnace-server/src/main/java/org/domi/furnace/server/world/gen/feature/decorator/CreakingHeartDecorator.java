// 바닐라 CreakingHeartDecorator: 사방이 원목인 줄기 칸 하나에 살아 있는(자연)  크리킹 심장을 넣는다.
package org.domi.furnace.server.world.gen.feature.decorator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.types.CreakingHeartBlock;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.TreeFeature;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.treedecorators.CreakingHeartDecorator")
public record CreakingHeartDecorator(float probability) implements TreeDecorator {

    private static final org.domi.furnace.server.block.Prop STATE = B.prop("creaking_heart_state");

    // Direction.values() 순서: down, up, north, south, west, east
    private static final int[][] SIDES = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    @Override
    public void place(Context context) {
        List<BlockPos> logs = context.logs();
        if (logs.isEmpty()) return;
        if (context.random().nextFloat() >= probability) return;
        List<BlockPos> shuffled = new ArrayList<>(logs);
        for (int j = shuffled.size(); j > 1; j--) Collections.swap(shuffled, j - 1, context.random().nextInt(j));   // Util.shuffle
        for (BlockPos pos : shuffled) {
            if (!surrounded(context, pos)) continue;
            context.setBlock(pos, CreakingHeartBlock.NATURAL.with(CreakingHeartBlock.STATE.with(B.defaultState("minecraft:creaking_heart"), CreakingHeartBlock.DORMANT), true));
            return;
        }
    }

    private static boolean surrounded(Context context, BlockPos pos) {
        for (int[] d : SIDES) {
            if (!context.checkBlock(new BlockPos(pos.x() + d[0], pos.y() + d[1], pos.z() + d[2]), TreeFeature::isLog)) return false;
        }
        return true;
    }
}
