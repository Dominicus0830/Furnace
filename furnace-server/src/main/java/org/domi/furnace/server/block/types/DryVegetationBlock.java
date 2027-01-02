// 바닐라 DryVegetationBlock: 마른 덤불(마른 풀의 바탕). #dry_vegetation_may_place_on 위에서 산다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.DryVegetationBlock")
public class DryVegetationBlock extends VegetationBlock {

    public DryVegetationBlock(int block) { super(block); }

    @Override
    protected boolean mayPlaceOn(int state, BlockLevel level, Pos pos) { return B.isTag(state, "minecraft:dry_vegetation_may_place_on"); }
}
