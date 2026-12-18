// 양조대가 양조를 시작할 때(연료 1 소모 직후) 양조대의 region 스레드에서 불린다. 취소할 수 없다(Paper 와 같다).
// brewingTime 은 남은 양조 틱(기본 400), recipeBrewTime 은 레시피 전체 시간(기본 400, 저장 안 됨).
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.event.block.BlockEvent;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class BrewingStartEvent extends BlockEvent {

    private final ItemStack source;
    private int brewingTime;
    private int recipeBrewTime = 400;

    public BrewingStartEvent(String world, BlockPos pos, ItemStack source, int brewingTime) {
        super(world, pos);
        this.source = source;
        this.brewingTime = brewingTime;
    }

    /** 재료 칸의 아이템. */
    public ItemStack source() { return source; }

    public int brewingTime() { return brewingTime; }

    public void setBrewingTime(int brewingTime) { this.brewingTime = brewingTime; }

    public int recipeBrewTime() { return recipeBrewTime; }

    public void setRecipeBrewTime(int recipeBrewTime) { this.recipeBrewTime = recipeBrewTime; }
}
