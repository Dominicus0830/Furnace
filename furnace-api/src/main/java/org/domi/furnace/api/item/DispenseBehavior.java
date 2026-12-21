// 발사기·공급기(공급기는 바닐라처럼 옮기기만 하므로 발사기만)가 그 아이템을 내보낼 때 서버 동작 대신 불리는 처리기.
package org.domi.furnace.api.item;

import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.World;

@FunctionalInterface
public interface DispenseBehavior {

    /**
     * 발사기를 가진 region 스레드에서 불린다. 돌려주는 스택이 그 칸에 남는다(하나 쏘았으면 개수를 하나 줄여 돌려준다). null 이면 그대로 둔다.
     *
     * @param slot 지금 쏘는 칸(모르면 -1)
     */
    ItemStack dispense(World world, BlockPos dispenser, int slot, ItemStack stack);
}
