package net.minecraft.world.inventory;

/** 제작 격자가 있는 창(제작대·플레이어 인벤토리)의 상위. 격자 칸은 하위 클래스의 창 칸으로 읽는다. */
class AbstractCraftingMenu {

    private int furnaceWidth, furnaceHeight;

    public AbstractCraftingMenu(MenuType<?> type, int containerId, int width, int height, net.minecraft.world.entity.player.Inventory inventory) {
        super(type, containerId);
        this.furnaceWidth = width;
        this.furnaceHeight = height;
    }

    public abstract Slot getResultSlot();

    public abstract java.util.List<Slot> getInputGridSlots();

    protected abstract net.minecraft.world.entity.player.Player owner();

    /** 서버가 연 창의 보기는 생성기 전용 생성자로 만들어져 크기를 받지 못한다 — 제작대 3×3. */
    public int getGridWidth() { return furnaceWidth == 0 ? 3 : furnaceWidth; }

    public int getGridHeight() { return furnaceHeight == 0 ? 3 : furnaceHeight; }

    public void fillCraftSlotsStackedContents(net.minecraft.world.entity.player.StackedItemContents contents) {
        for (Slot slot : getInputGridSlots()) contents.accountSimpleStack(slot.getItem());
    }

    /** 레시피 책으로 채우기는 서버 창이 쥔다. */
    public RecipeBookMenu.PostPlaceAction handlePlacement(boolean craftAll, boolean creative, net.minecraft.world.item.crafting.RecipeHolder<?> recipe,
                                                          net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.player.Inventory inventory) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractCraftingMenu#handlePlacement", "recipe-book placement is handled by the server's own window");
    }
}
