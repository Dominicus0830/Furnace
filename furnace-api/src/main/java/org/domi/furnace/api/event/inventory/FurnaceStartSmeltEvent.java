// 화로·훈연기·용광로가 한 재료를 굽기 시작할 때(진행 0 에서 처음 한 틱 전) 블록의 region 스레드에서 불린다. 취소할 수 없다(Paper 와 같다). totalCookTime 을 바꾸면 그 틱부터 쓰인다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.event.block.BlockEvent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class FurnaceStartSmeltEvent extends BlockEvent {

    private final ItemStack source;
    private final String recipeId;
    private int totalCookTime;

    public FurnaceStartSmeltEvent(String world, BlockPos pos, ItemStack source, String recipeId, int totalCookTime) {
        super(world, pos);
        this.source = source;
        this.recipeId = recipeId;
        this.totalCookTime = totalCookTime;
    }

    /** 굽는 아이템. */
    public ItemStack source() { return source; }

    /** 쓰이는 레시피의 키(예: minecraft:cooked_beef_from_campfire_cooking). */
    public String recipeId() { return recipeId; }

    public int totalCookTime() { return totalCookTime; }

    public void setTotalCookTime(int totalCookTime) { this.totalCookTime = totalCookTime; }
}
