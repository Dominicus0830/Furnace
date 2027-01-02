// 바닐라 CactusFlowerBlock: 선인장 꽃. 선인장·경작지·윗면 가운데가 단단한 블록 위에서 산다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockInfo;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.CactusFlowerBlock")
public class CactusFlowerBlock extends VegetationBlock {

    private static final int CACTUS = B.id("cactus"), FARMLAND = B.id("farmland");

    public CactusFlowerBlock(int block) { super(block); }

    @Override
    protected boolean mayPlaceOn(int state, BlockLevel level, Pos pos) {
        return B.is(state, CACTUS) || B.is(state, FARMLAND) || B.isFaceSturdy(state, level, pos, Dir.UP, BlockInfo.CENTER);
    }
}
