// 바닐라 Hopper: 깔때기·깔때기 수레 공통 — 기준 좌표(getLevelX/Y/Z)와 칸.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.BlockLevel;

@VanillaPort("net.minecraft.world.level.block.entity.Hopper")
public interface Hopper {
    double levelX();

    double levelY();

    double levelZ();

    HopperBlockEntity.Inv hopperInv(BlockLevel level);
}
