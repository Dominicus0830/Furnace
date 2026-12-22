package net.minecraft.world.inventory;

/** 화로류 창. 서버가 연 창의 보기와 플러그인이 만든 창 모두 칸 순서가 바닐라와 같아 칸 번호로 읽는다. */
class AbstractFurnaceMenu {

    public int getGridWidth() { return 1; }

    public int getGridHeight() { return 1; }

    public RecipeBookType getRecipeBookType() {
        if (this instanceof BlastFurnaceMenu) return RecipeBookType.BLAST_FURNACE;
        return this instanceof SmokerMenu ? RecipeBookType.SMOKER : RecipeBookType.FURNACE;
    }
}
