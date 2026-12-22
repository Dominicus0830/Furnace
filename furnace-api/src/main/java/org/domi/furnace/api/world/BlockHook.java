// 바닐라 블록 종류의 반응에 코드를 끼운다. {@link BlockHooks#register} 로 건다.
package org.domi.furnace.api.world;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.item.ItemUseContext;
import org.domi.furnace.api.item.ItemUseResult;

/**
 * 필요한 것만 재정의한다. {@code true}(use 는 PASS 가 아닌 값)를 돌려주면 그 자리의 바닐라 반응을 하지 않는다. {@code false} 면 바닐라가 이어간다.
 * 모두 그 칸을 가진 region 스레드에서 불린다. {@link org.domi.furnace.api.world.custom.CustomBlocks} 사용자 블록 칸에는 불리지 않는다.
 */
public interface BlockHook {

    /** 무작위 틱. 바닐라에서 무작위 틱을 받는 상태(작물·잎·잔디 따위)에만 불린다. */
    default boolean randomTick(World world, BlockPos pos, BlockData block) { return false; }

    /** 예약 틱(물 흐름이 아닌 블록 자신의 예약 — 모래 낙하·버튼 풀림 따위). */
    default boolean scheduledTick(World world, BlockPos pos, BlockData block) { return false; }

    /**
     * 이웃 블록이 바뀌었다(바닐라 neighborChanged — 레드스톤 신호 변화 포함). from 은 바뀐 칸.
     * 모양 갱신(음표 블록 악기·울타리 연결·붙어 있던 것이 떨어짐)은 여기가 아니라 BlockPhysicsEvent 로 막는다.
     */
    default boolean neighborChanged(World world, BlockPos pos, BlockData block, BlockPos from) { return false; }

    /** 오른쪽 클릭(손마다 한 번, 웅크리고 손에 뭔가 들었으면 불리지 않는다). PASS 면 바닐라가 이어간다. */
    default ItemUseResult use(BlockData block, ItemUseContext ctx) { return ItemUseResult.PASS; }

    /** 엔티티·플레이어가 그 위를 디뎠다(매 틱·이동마다, 가볍게). */
    default boolean stepOn(Entity entity, BlockPos pos, BlockData block) { return false; }
}
