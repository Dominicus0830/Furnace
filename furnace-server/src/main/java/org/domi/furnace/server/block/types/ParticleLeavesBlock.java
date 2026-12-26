// 바닐라 ParticleLeavesBlock: 벚나무·창백한 참나무 잎. 잎과 같고 떨어지는 입자(확률·종류)만 다르다 — 입자는 클라이언트가 만든다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.level.block.ParticleLeavesBlock")
public class ParticleLeavesBlock extends LeavesBlock {

    public ParticleLeavesBlock(int block) { super(block); }
}
