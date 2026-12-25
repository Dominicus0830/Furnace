package net.minecraft.world.inventory;

/**
 * 제작 격자가 있는 창(제작대·플레이어 인벤토리)의 상위. {@code craftSlots}·{@code resultSlots} 는 처음 읽을 때 만든다({@link org.domi.furnace.compat.nms.NmsCraftSlots}):
 * 플러그인이 만든 제작대는 Paper 컨테이너, 서버가 연 창의 보기와 인벤토리 창은 그 창 칸을 비추는 것이다.
 */
class AbstractCraftingMenu {

    private int furnaceWidth, furnaceHeight;
    private net.minecraft.world.entity.player.Player furnacePlayer;
    private TransientCraftingContainer furnaceCraft;
    private ResultContainer furnaceResult;

    public AbstractCraftingMenu(MenuType<?> type, int containerId, int width, int height, net.minecraft.world.entity.player.Inventory inventory) {
        super(type, containerId);
        this.furnaceWidth = width;
        this.furnaceHeight = height;
        this.furnacePlayer = inventory.player;
    }

    /** 호환 모듈 전용({@code craftSlots} 칸): 창마다 같은 객체. */
    public final synchronized TransientCraftingContainer furnaceCraftSlots() {
        if (furnaceCraft == null) {
            furnaceCraft = org.domi.furnace.compat.nms.NmsCraftSlots.craft(this, furnacePlayer);
            furnaceCraft.resultInventory = furnaceResultSlots();
        }
        return furnaceCraft;
    }

    /** 호환 모듈 전용({@code resultSlots} 칸). */
    public final synchronized ResultContainer furnaceResultSlots() {
        if (furnaceResult == null) furnaceResult = org.domi.furnace.compat.nms.NmsCraftSlots.result(this);
        return furnaceResult;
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
}
