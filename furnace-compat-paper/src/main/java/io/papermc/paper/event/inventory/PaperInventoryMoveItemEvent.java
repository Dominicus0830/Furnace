package io.papermc.paper.event.inventory;

import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** Paper: 리스너가 아이템을 읽거나 바꿨는지 적어 두는 이동 이벤트(깔때기 몸통이 건너뛸지 가른다). */
public class PaperInventoryMoveItemEvent extends InventoryMoveItemEvent {

    public boolean calledGetItem;
    public boolean calledSetItem;

    public PaperInventoryMoveItemEvent(Inventory source, ItemStack item, Inventory destination, boolean didSourceInitiate) {
        super(source, item, destination, didSourceInitiate);
    }

    @Override
    public ItemStack getItem() {
        calledGetItem = true;
        return super.getItem();
    }

    @Override
    public void setItem(ItemStack item) {
        super.setItem(item);
        calledSetItem = true;
    }
}
