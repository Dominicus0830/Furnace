package net.minecraft.world.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 창의 칸 하나(Mojang 이름 shim): 컨테이너의 한 칸을 창 번호({@link #index})로 보는 창구. 서버가 연 창의 칸은 호환 모듈이 만들고, 플레이어 인벤토리 칸은 그
 * 플레이어의 {@link net.minecraft.world.entity.player.Inventory}, 창이 가진 컨테이너 칸은 그 창의 컨테이너 보기를 컨테이너로 가진다. 화면 좌표({@link #x}·{@link #y})는
 * 서버에 없어 서버 창에서는 0 이다.
 * 플러그인이 상속해 제 창에 넣을 수 있다 — 서버가 그 창의 칸을 다룰 때 모든 멤버를 이 객체의 가상 호출로 묻는다(server.port.PluginDrivenMenu).
 */
@org.domi.furnace.compat.nms.NmsInheritable
class Slot {

    public final int slot;
    public int index;
    public final int x;
    public final int y;
    public final Container container;

    public Slot(Container container, int slot, int x, int y) {
        this.container = container;
        this.slot = slot;
        this.x = x;
        this.y = y;
    }

    public ItemStack getItem() { return container.getItem(slot); }

    public boolean hasItem() { return !getItem().isEmpty(); }

    public void set(ItemStack stack) {
        container.setItem(slot, stack);
        setChanged();
    }

    /** 바닐라: 플레이어가 놓은 값이 칸에 들어간다(서버 창에서는 {@link #set} 과 같다). */
    public void setByPlayer(ItemStack stack) { setByPlayer(stack, getItem()); }

    public void setByPlayer(ItemStack stack, ItemStack previous) { set(stack); }

    /** 바닐라: 결과 칸에서 꺼낸 만큼(newItem 이 줄어든 수)을 알린다. */
    public void onQuickCraft(ItemStack newItem, ItemStack original) {
        int n = original.getCount() - newItem.getCount();
        if (n > 0) onQuickCraft(original, n);
    }

    protected void onQuickCraft(ItemStack stack, int amount) {}

    protected void onSwapCraft(int amount) {}

    /** 서버 창이 부르는 onSwapCraft(protected) 의 문 — 플러그인 칸 재정의로 간다. */
    public final void furnaceOnSwapCraft(int amount) { onSwapCraft(amount); }

    protected void checkTakeAchievements(ItemStack stack) {}

    public void onTake(Player player, ItemStack stack) { setChanged(); }

    /** 바닐라 tryRemove: 꺼낼 수 있으면 꺼낸 스택, 아니면 빈 Optional(남은 칸이 비면 setByPlayer(EMPTY, 꺼낸 것)). */
    public java.util.Optional<ItemStack> tryRemove(int min, int max, Player player) {
        if (!mayPickup(player)) return java.util.Optional.empty();
        if (!allowModification(player) && max < getItem().getCount()) return java.util.Optional.empty();
        min = Math.min(min, max);
        ItemStack taken = remove(min);
        if (taken.isEmpty()) return java.util.Optional.empty();
        if (getItem().isEmpty()) setByPlayer(ItemStack.EMPTY, taken);
        return java.util.Optional.of(taken);
    }

    public ItemStack safeTake(int min, int max, Player player) {
        java.util.Optional<ItemStack> taken = tryRemove(min, max, player);
        taken.ifPresent(s -> onTake(player, s));
        return taken.orElse(ItemStack.EMPTY);
    }

    public ItemStack safeInsert(ItemStack stack) { return safeInsert(stack, stack.getCount()); }

    /** 바닐라 safeInsert: 넣을 수 있는 만큼 넣고 넘긴 스택(줄어든 그 객체)을 돌려준다. */
    public ItemStack safeInsert(ItemStack stack, int count) {
        if (stack.isEmpty() || !mayPlace(stack)) return stack;
        ItemStack cur = getItem();
        int n = Math.min(Math.min(count, stack.getCount()), getMaxStackSize(stack) - cur.getCount());
        if (cur.isEmpty()) {
            setByPlayer(stack.split(n));
        } else if (ItemStack.isSameItemSameComponents(cur, stack)) {
            stack.shrink(n);
            cur.grow(n);
            setByPlayer(cur);
        }
        return stack;
    }

    public void setChanged() { container.setChanged(); }

    public int getContainerSlot() { return slot; }

    public int getMaxStackSize() { return container.getMaxStackSize(); }

    public int getMaxStackSize(ItemStack stack) { return Math.min(getMaxStackSize(), stack.getMaxStackSize()); }

    public ItemStack remove(int amount) { return container.removeItem(slot, amount); }

    public boolean mayPlace(ItemStack stack) { return true; }

    public boolean mayPickup(Player player) { return true; }

    public boolean isActive() { return true; }

    public boolean isFake() { return false; }

    public boolean isHighlightable() { return true; }

    public boolean allowModification(Player player) { return mayPickup(player) && mayPlace(getItem()); }
}
