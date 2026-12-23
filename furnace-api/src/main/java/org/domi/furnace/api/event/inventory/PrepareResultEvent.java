// 숫돌·대장장이 작업대·석재 절단기·베틀·지도 제작대의 결과가 정해진 직후, 연 사람의 region 스레드에서 불린다(Paper PrepareResultEvent).
// 모루는 PrepareAnvilEvent 가 따로 있다. 결과를 바꿀 수 있다.
package org.domi.furnace.api.event.inventory;

import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.item.ItemStack;

public final class PrepareResultEvent extends InventoryEvent {

    private ItemStack result;

    public PrepareResultEvent(Player player, InventorySnapshot inventory, ItemStack result) {
        super(player, inventory);
        this.result = result;
    }

    public ItemStack result() { return result; }

    /** EMPTY 면 결과 칸을 비운다. 서버가 모르는 아이템이면 원래 결과를 둔다. */
    public void setResult(ItemStack result) { this.result = Objects.requireNonNull(result, "result"); }
}
