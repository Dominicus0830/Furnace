// 자동 제작기(crafter)가 조합법을 찾아 만들기 직전에 블록의 region 스레드에서 불린다(Paper CrafterCraftEvent).
// 취소하면 아무것도 만들지 않고 재료도 그대로다. result 를 바꾸면 그것을 내놓는다(빈 아이템이면 재료만 줄고 결과는 없다).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

public final class CrafterCraftEvent extends BlockEvent implements Cancellable {

    private final String recipeKey;
    private final ItemStack[] matrix;
    private ItemStack result;
    private boolean cancelled;

    public CrafterCraftEvent(String world, BlockPos pos, String recipeKey, ItemStack[] matrix, ItemStack result) {
        super(world, pos);
        this.recipeKey = recipeKey;
        this.matrix = matrix;
        this.result = result;
    }

    /** 조합법 키(minecraft:oak_planks). */
    public String recipeKey() { return recipeKey; }

    /** 제작기 아홉 칸의 사본(왼쪽 위부터). */
    public ItemStack[] matrix() { return matrix.clone(); }

    public ItemStack result() { return result; }

    public void setResult(ItemStack result) { this.result = java.util.Objects.requireNonNull(result, "result"); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
