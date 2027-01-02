// 바닐라 PlaceOnGroundDecorator 이식 — 나무 밑동 둘레 땅 위에 낙엽(leaf_litter) 등을 뿌린다(1.21.5+).
package org.domi.furnace.server.world.gen.feature.decorator;

import java.util.List;
import org.domi.furnace.server.world.BlockAttrs;
import org.domi.furnace.server.world.StateIds;
import org.domi.furnace.server.world.gen.carver.WorldgenRandom;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.StateProvider;
import org.domi.furnace.server.world.gen.feature.TreeFeature;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.treedecorators.PlaceOnGroundDecorator")
public record PlaceOnGroundDecorator(int tries, int radius, int height, StateProvider provider) implements TreeDecorator {

    @Override
    public void place(Context context) {
        List<BlockPos> list = TreeFeature.lowestTrunkOrRoot(context.roots(), context.logs());
        if (list.isEmpty()) return;
        int y = list.get(0).y();
        int minX = list.get(0).x(), maxX = minX, minZ = list.get(0).z(), maxZ = minZ;
        for (BlockPos p : list) {
            if (p.y() != y) continue;
            minX = Math.min(minX, p.x());
            maxX = Math.max(maxX, p.x());
            minZ = Math.min(minZ, p.z());
            maxZ = Math.max(maxZ, p.z());
        }
        minX -= radius;
        maxX += radius;
        minZ -= radius;
        maxZ += radius;
        int minY = y - height, maxY = y + height;
        WorldgenRandom random = context.random();
        for (int i = 0; i < tries; i++) {
            int x = random.nextInt(maxX - minX + 1) + minX;
            int py = random.nextInt(maxY - minY + 1) + minY;
            int z = random.nextInt(maxZ - minZ + 1) + minZ;
            placeAbove(context, x, py, z);
        }
    }

    private void placeAbove(Context context, int x, int y, int z) {
        int above = context.view().getBlock(x, y + 1, z);
        if (!TreeFeature.isAir(above) && (above < StateIds.VINE_FIRST || above > StateIds.VINE_LAST)) return;
        if (!BlockAttrs.get().isSolidRender(context.view().getBlock(x, y, z))) return;
        if (context.view().getMotionBlockingNoLeavesY(x, z) > y) return;
        context.view().setBlock(x, y + 1, z, provider.getState(context.random(), x, y + 1, z));
        context.decorations().add(new BlockPos(x, y + 1, z));
    }
}
