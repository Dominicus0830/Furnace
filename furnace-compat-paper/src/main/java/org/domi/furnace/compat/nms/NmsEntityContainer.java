package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.inventory.Inventory;

/**
 * 몹의 {@code SimpleContainer}(바닐라 {@code AbstractVillager.inventory}·{@code AbstractHorse.inventory}, 2026-12-17): 월드에 있는 몹이면 서버 몹의 칸이 사실이다.
 * 껍데기 {@code SimpleContainer} 의 Paper 몸통을 그대로 쓰되, 공개 메서드마다 주인 스레드에서 "서버 칸을 읽어 {@code items} 에 채우고 → Paper 몸통 → 달라진 칸을
 * 서버에 쓴다"를 한 덩어리로 돈다(안쪽 호출은 바깥 덩어리 안이라 다시 동기화하지 않는다). 돌려주는 스택은 칸에 묶여 있어 고치면 칸이 바뀐다({@link ItemStack#liveContainerSlot}).
 * 월드 밖 몹은 껍데기 자신의 칸(Paper 처럼 월드에 넣기 전에는 자기 칸)이고, 넣을 때 옮기지는 않는다. 차이: 공개 필드 {@code items} 를 직접 읽는 코드는 마지막 동기화 값을 본다.
 */
public final class NmsEntityContainer extends SimpleContainer {

    private final Mob owner;
    private int depth;

    public NmsEntityContainer(Mob owner, int size) {
        super(size);
        this.owner = owner;
    }

    private boolean linked() { return owner != null && owner.furnaceHandleOrNull() != null; }

    private ItemStack live(int slot, org.domi.furnace.api.item.ItemStack now) {
        return ItemStack.liveContainerSlot((expect, next) -> owner.furnaceContainerCall("Container#slot", inv -> inv.update(slot, cur -> cur.equals(expect) ? next : null).join()), now);
    }

    private <T> T sync(String what, Supplier<T> body) {
        if (depth > 0 || !linked()) return body.get();
        return owner.furnaceContainerCall(what, inv -> {
            depth++;
            try {
                List<org.domi.furnace.api.item.ItemStack> before = inv.contents().join();
                var mine = super.getItems();
                int n = Math.min(before.size(), mine.size());
                for (int i = 0; i < n; i++) mine.set(i, live(i, before.get(i)));
                T result = body.get();
                for (int i = 0; i < n; i++) {
                    ItemStack s = mine.get(i);
                    var now = s.furnaceValue();
                    if (!now.equals(before.get(i))) {
                        inv.set(i, now).join();
                        s.furnaceBindLive((expect, next) -> false);   // 아래서 칸 번호로 다시 묶는다
                        mine.set(i, live(i, now));
                    }
                }
                return result;
            } finally {
                depth--;
            }
        });
    }

    @Override public ItemStack getItem(int slot) { return sync("Container#getItem", () -> super.getItem(slot)); }

    @Override public List<ItemStack> removeAllItems() { return sync("SimpleContainer#removeAllItems", () -> super.removeAllItems()); }

    @Override public ItemStack removeItem(int slot, int amount) { return sync("Container#removeItem", () -> super.removeItem(slot, amount)); }

    @Override public ItemStack removeItemType(net.minecraft.world.item.Item item, int amount) { return sync("SimpleContainer#removeItemType", () -> super.removeItemType(item, amount)); }

    @Override public ItemStack addItem(ItemStack stack) { return sync("SimpleContainer#addItem", () -> super.addItem(stack)); }

    @Override public boolean canAddItem(ItemStack stack) { return sync("SimpleContainer#canAddItem", () -> super.canAddItem(stack)); }

    @Override public ItemStack removeItemNoUpdate(int slot) { return sync("Container#removeItemNoUpdate", () -> super.removeItemNoUpdate(slot)); }

    @Override public void setItem(int slot, ItemStack stack) { sync("Container#setItem", () -> { super.setItem(slot, stack); return null; }); }

    @Override public boolean isEmpty() { return sync("Container#isEmpty", () -> super.isEmpty()); }

    @Override public void clearContent() { sync("Container#clearContent", () -> { super.clearContent(); return null; }); }

    @Override public List<ItemStack> getContents() { return sync("SimpleContainer#getContents", () -> super.getContents()); }

    @Override public net.minecraft.core.NonNullList<ItemStack> getItems() { return sync("SimpleContainer#getItems", () -> super.getItems()); }
}
