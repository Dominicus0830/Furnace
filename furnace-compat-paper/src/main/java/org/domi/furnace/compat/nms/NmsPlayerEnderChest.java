package org.domi.furnace.compat.nms;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.ItemStack;

/**
 * 접속한 플레이어의 {@code getEnderChestInventory()}(바닐라·Paper {@code PlayerEnderChestContainer}, 2026-12-19): 서버 플레이어의 엔더 상자 27칸이 사실이다.
 * 껍데기 {@code SimpleContainer}/{@code PlayerEnderChestContainer} 의 Paper 몸통을 그대로 쓰되 공개 칸 메서드마다 {@link NmsContainerSync} 로 서버 칸에 묶는다
 * (플레이어마다 같은 객체, 바닐라와 같다). 서버 엔더 상자는 메서드마다 잠그므로 어느 스레드에서든 안전하고, 열려 있는 창의 클라이언트 동기화는 그 창의 다음 틱이 한다.
 * {@code fromTag}·{@code createTag}·{@code startOpen}·{@code stopOpen} 은 Paper 몸통이 칸 메서드를 거쳐 가므로 따로 묶지 않는다.
 * 공개 필드 {@code items} 를 직접 읽는 코드에는 서버 칸을 비춘 목록을 준다(목록에 쓰면 칸이 바뀐다 — Paper 의 칸 목록과 같다).
 */
public final class NmsPlayerEnderChest extends PlayerEnderChestContainer implements NmsBoundView {

    private final NmsContainerSync link;

    public NmsPlayerEnderChest(Player owner, Supplier<org.domi.furnace.api.entity.Player> handle) {
        super(owner);
        this.link = new NmsContainerSync(new NmsContainerSync.Caller() {
            @Override public <T> T call(String what, java.util.function.Function<org.domi.furnace.api.inventory.Inventory, T> task) {
                return task.apply(handle.get().enderChest());
            }
        }, () -> true, super::getItems);
    }

    private final NmsContainerList items = NmsContainerList.of(this);

    /** 덩어리 안(Paper 몸통이 도는 중)이면 제 칸 목록 — 앞뒤로 서버 칸과 맞춘다. 상위 생성자 동안은 link 가 아직 null 이다. */
    @Override
    public boolean furnaceBound() { return link != null && items != null && !(Thread.holdsLock(link) && link.inside()); }

    @Override
    public Object furnaceBoundField(String key) {
        if (key.equals("SimpleContainer#items")) return items;
        throw new IllegalArgumentException(key);
    }

    @Override
    public void furnaceSetBoundField(String key, Object value) { throw new IllegalArgumentException(key); }

    /** 서버 칸 읽기·쓰기가 호출 스레드에서 바로 끝나므로(스레드를 넘기지 않는다) 다른 스레드의 동시 호출은 한 덩어리씩 줄 세운다. */
    private <T> T sync(String what, Supplier<T> body) {
        synchronized (link) { return link.sync(what, body); }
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

    /** Paper 는 칸 목록 자체를 준다 — 목록에 쓰면 서버 칸이 바뀐다(사본이면 목록으로 꺼낸 아이템이 칸에 남는다). */
    @Override public List<ItemStack> getContents() { return furnaceBound() ? items : super.getContents(); }

    @Override public net.minecraft.core.NonNullList<ItemStack> getItems() { return furnaceBound() ? items : super.getItems(); }
}
