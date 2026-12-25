package net.minecraft.world.inventory;

/** 화로류 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class AbstractFurnaceMenu {

    public void furnaceView$fillCraftSlotsStackedContents(net.minecraft.world.entity.player.StackedItemContents contents) {
        for (int i = 0; i < 3; i++) contents.accountStack(getSlot(i).getItem());
    }

    /** 바닐라: 연료 표에 있는 아이템인가. */
    protected boolean isFuel(net.minecraft.world.item.ItemStack stack) { return !stack.isEmpty() && org.domi.furnace.compat.paper.Compat.furnace().gameRegistries()
            .fuelBurnTime(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) > 0; }

    public RecipeBookType getRecipeBookType() {
        if (this instanceof BlastFurnaceMenu) return RecipeBookType.BLAST_FURNACE;
        return this instanceof SmokerMenu ? RecipeBookType.SMOKER : RecipeBookType.FURNACE;
    }
}
