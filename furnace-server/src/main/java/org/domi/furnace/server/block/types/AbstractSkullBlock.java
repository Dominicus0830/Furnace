// 바닐라 AbstractSkullBlock: 머리·해골.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.level.block.AbstractSkullBlock")
public abstract class AbstractSkullBlock extends BaseEntityBlock {

    protected AbstractSkullBlock(int block) { super(block); }

    @Override
    public org.domi.furnace.server.block.entity.BlockEntity newBlockEntity(Pos pos, int state) {
        return new org.domi.furnace.server.block.entity.SkullBlockEntity(pos, state);
    }
}
