// 바닐라 BarrierBlock: 보이지 않는 벽. 동작은 없다(빛·충돌은 블록 표).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockBehavior;

@VanillaPort("net.minecraft.world.level.block.BarrierBlock")
public class BarrierBlock extends BlockBehavior {

    public BarrierBlock(int block) { super(block); }
}
