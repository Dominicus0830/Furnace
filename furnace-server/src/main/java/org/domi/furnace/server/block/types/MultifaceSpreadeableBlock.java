// 바닐라 MultifaceSpreadeableBlock: 스스로 번지는 다면 블록(발광 이끼·스컬크 맥).
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.block.MultifaceSpreadeableBlock")
public abstract class MultifaceSpreadeableBlock extends MultifaceBlock {

    protected MultifaceSpreadeableBlock(int block) { super(block); }

    public abstract MultifaceSpreader getSpreader();
}
