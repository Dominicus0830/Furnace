package org.domi.furnace.server.world.gen.feature.decorator;

import java.util.List;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;
import org.domi.furnace.server.world.gen.feature.TreeConfig;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator")
public interface TreeDecorator {
    void place(Context context);

    record Context(
        FeatureWorldView view,
        WorldgenRandom random,
        List<BlockPos> roots,
        List<BlockPos> logs,
        List<BlockPos> leaves,
        List<BlockPos> decorations,
        TreeConfig config
    ) {
        /** checkBlock: 그 칸의 상태가 조건에 맞는가. */
        public boolean checkBlock(BlockPos p, java.util.function.IntPredicate test) { return test.test(view.getBlock(p.x(), p.y(), p.z())); }

        /** setBlock: 놓은 칸은 나무 장식 목록에 넣는다(잎 거리 갱신 상자에 든다). */
        public void setBlock(BlockPos p, int state) {
            view.setBlock(p.x(), p.y(), p.z(), state);
            decorations.add(p);
        }
    }
}
