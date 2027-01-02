// 바닐라 AttachedToLogsDecorator 이식 — 쓰러진 나무 통나무에 버섯 등을 붙인다(1.21.5+).
package org.domi.furnace.server.world.gen.feature.decorator;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.StateProvider;
import org.domi.furnace.server.world.gen.feature.TreeFeature;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.treedecorators.AttachedToLogsDecorator")
public record AttachedToLogsDecorator(float probability, StateProvider provider, List<TreeFeature.Direction> directions)
        implements TreeDecorator {

    @Override
    public void place(Context context) {
        WorldgenRandom random = context.random();
        // Util.shuffledCopy — 뒤에서부터 nextInt(i) 와 바꾼다.
        List<BlockPos> logs = new ArrayList<>(context.logs());
        for (int i = logs.size(); i > 1; i--) {
            int j = random.nextInt(i);
            logs.set(j, logs.set(i - 1, logs.get(j)));
        }
        for (BlockPos pos : logs) {
            TreeFeature.Direction dir = directions.get(random.nextInt(directions.size()));
            int x = pos.x() + dir.dx(), y = pos.y() + dir.dy(), z = pos.z() + dir.dz();
            if (random.nextFloat() <= probability && TreeFeature.isAir(context.view().getBlock(x, y, z))) {
                context.view().setBlock(x, y, z, provider.getState(random, x, y, z), 19);   // 바닐라 장식 쓰기 flags
                context.decorations().add(new BlockPos(x, y, z));
            }
        }
    }
}
