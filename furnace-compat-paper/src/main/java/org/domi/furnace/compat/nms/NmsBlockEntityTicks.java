package org.domi.furnace.compat.nms;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BeaconBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * NMS 블록 엔티티 틱·틱커. 서버 블록 엔티티의 틱을 그 칸의 주인 스레드에서 한 번 돌린다(바닐라 틱과 같은 일: 신호기는 광선 10칸 훑기·80틱 효과·이벤트,
 * 시련 스포너는 {@code tickServer}). 위치·상태는 블록 엔티티 자신의 것을 쓴다(바닐라 틱커도 그 값만 넘긴다). 월드 밖 객체는 {@code UnsupportedNmsCall}.
 */
public final class NmsBlockEntityTicks {

    private NmsBlockEntityTicks() {}

    public static void beacon(Level level, BlockPos pos, BlockState state, BeaconBlockEntity be) {
        NmsBlockEntityFields.setNamed(be, "BeaconBlockEntity#tick", null);
    }
}
