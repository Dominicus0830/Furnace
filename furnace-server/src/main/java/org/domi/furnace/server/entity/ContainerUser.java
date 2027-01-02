// 바닐라 ContainerUser: 플레이어가 아니면서 용기를 열어 두는 생물(구리 골렘). 여는 사람 수를 다시 셀 때 함께 센다.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.Pos;

@VanillaPort("net.minecraft.world.entity.ContainerUser")
public interface ContainerUser {
    /** 그 칸 용기를 이 생물이 열어 두었는가. */
    boolean hasContainerOpen(Pos pos);

    /** 용기를 열 때 닿는 거리 — 다시 셀 때 둘레를 이 값 + 4 까지 본다. */
    double getContainerInteractionRange();
}
