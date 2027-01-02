// 바닐라 SandBlock: 모래(주변 소리만 다르다 — 클라). 떨어지는 동작은 ColoredFallingBlock.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.block.SandBlock")
public class SandBlock extends ColoredFallingBlock {

    public SandBlock(int block) { super(block); }
}
