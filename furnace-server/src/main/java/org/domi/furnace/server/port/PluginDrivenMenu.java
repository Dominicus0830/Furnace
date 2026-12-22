// 플러그인이 직접 만든 창의 서버 짝(docs/roadmap/plugin-menus-2026-12-19.md 6장): 칸·컨테이너는 호환 객체에 묻고, 클릭·동기화는 서버 몸통.
package org.domi.furnace.server.port;

import java.util.Optional;
import org.domi.furnace.api.internal.port.PluginMenuPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.menu.AbstractContainerMenu;
import org.domi.furnace.server.menu.ClickType;
import org.domi.furnace.server.menu.Container;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.menu.PluginWindowGate;
import org.domi.furnace.server.menu.Slot;

/**
 * 플러그인이 {@code AbstractContainerMenu} 를 직접 상속해 만든 창(InvSee++ 꼴). 칸은 {@link ProxySlot} — 읽기·쓰기·판정을 모두 플러그인 Slot 객체의 가상 호출로
 * 묻는다(재정의가 없으면 호환 Slot 의 바닐라 몸통). 서버는 바닐라 클릭({@code doClick})·빠른 이동 루프·커서·상태 번호·동기화를 돌린다.
 * <p>창 멤버(클릭·닫기·컨테이너 바뀜·버튼·변경 알리기·줍기·끌기)는 플러그인이 재정의했으면 갈고리로, 같은 멤버가 갈고리 안에서 다시 불리면(플러그인의
 * {@code super.x()} 가 이식 줄로 돌아옴) 서버 몸통이다. {@code stillValid}·{@code quickMoveStack} 은 바닐라에서 추상이라 늘 플러그인. 모두 메뉴 잠금 안.
 */
public final class PluginDrivenMenu extends AbstractContainerMenu {

    final org.domi.furnace.server.entity.Player owner;
    final int key;
    private final PluginMenuPort.DrivenHooks hooks;
    /** 갈고리를 돌리는 중인 멤버 비트(재진입이면 서버 몸통). 메뉴 잠금 안에서만 바뀐다. */
    private int inHook;

    PluginDrivenMenu(org.domi.furnace.server.entity.Player owner, int key, int containerId, String menuType, int[] slotContainers, int[] slotIndexes,
                     int[] containerSizes, PluginMenuPort.DrivenHooks hooks) {
        super(menuType, containerId);
        this.owner = owner;
        this.key = key;
        this.hooks = hooks;
        PluginWindowGate.markUsed();
        ProxyContainer[] cs = new ProxyContainer[containerSizes.length];
        for (int i = 0; i < cs.length; i++) cs[i] = new ProxyContainer(i, containerSizes[i]);
        for (int i = 0; i < slotContainers.length; i++) addSlot(new ProxySlot(cs[slotContainers[i]], slotIndexes[i]));
        // 플러그인 창의 데이터 칸(2026-12-21): 값은 플러그인 DataSlot 에 묻고, 바뀜 알리기·보내기는 서버 몸통(바닐라 broadcastChanges·sendAllDataToRemote)
        for (int i = 0, n = hooks.dataSlotCount(); i < n; i++) {
            int k = i;
            addDataSlot(org.domi.furnace.server.menu.DataSlot.of(() -> hooks.dataGet(k), v -> hooks.dataSet(k, v)));
        }
    }

    private static org.domi.furnace.api.entity.Player api(MenuPlayer p) {
        var e = p == null ? null : p.entityPlayer();
        return e == null || !(e.apiHandle() instanceof org.domi.furnace.api.entity.Player h) ? null : h;
    }

    private static ItemStack in(org.domi.furnace.api.item.ItemStack a) { return PortKinds.item(a, "plugin menu slot"); }

    private static org.domi.furnace.api.item.ItemStack out(ItemStack s) { return PortKinds.itemOut(s); }

    /** 이식 줄로 막 들어온 멤버 비트 — 그 멤버의 첫 진입은 서버 몸통(호환 쪽 호출은 늘 플러그인 재정의의 super 이거나 재정의 없는 바탕 호출). */
    private int portBit;

    /**
     * 호환 쪽 이식 줄({@code PortGuards.onMenu})이 이 창에 거는 일. 플러그인 코드가 제 재정의를 직접 부르면 JVM 이 먼저 재정의로 보내고, 그 super 가 여기로
     * 오므로 갈고리를 다시 걸면 재정의가 두 번 돈다 — 그래서 이름이 가리키는 멤버의 첫 진입만 몸통으로 돌린다(그 몸통이 부르는 다른 멤버는 갈고리 그대로).
     */
    <T> T fromPort(String what, java.util.function.Supplier<T> task) {
        int saved = portBit;
        portBit = memberBit(what);
        try {
            return task.get();
        } finally {
            portBit = saved;
        }
    }

    private static int memberBit(String what) {
        int at = what == null ? -1 : what.indexOf('#');
        return switch (at < 0 ? "" : what.substring(at + 1)) {
            case "clicked" -> PluginMenuPort.H_CLICKED;
            case "removed" -> PluginMenuPort.H_REMOVED;
            case "slotsChanged" -> PluginMenuPort.H_SLOTS_CHANGED;
            case "clickMenuButton" -> PluginMenuPort.H_CLICK_MENU_BUTTON;
            case "broadcastChanges" -> PluginMenuPort.H_BROADCAST_CHANGES;
            case "canTakeItemForPickAll" -> PluginMenuPort.H_CAN_TAKE_FOR_PICK_ALL;
            case "canDragTo" -> PluginMenuPort.H_CAN_DRAG_TO;
            default -> 0;
        };
    }

    /** 재정의했고 그 멤버를 돌리는 중이 아니며 이식 줄로 막 들어온 멤버가 아니면 들어간다(끝나면 {@link #leave}). */
    private boolean enter(int bit) {
        if ((portBit & bit) != 0) {
            portBit &= ~bit;
            return false;
        }
        if ((hooks.overrides() & bit) == 0 || (inHook & bit) != 0) return false;
        inHook |= bit;
        return true;
    }

    private void leave(int bit) { inHook &= ~bit; }

    private int slotNo(Slot s) { return s == null ? -1 : s.index; }

    // ------------------------------------------------------------------ 한 번에 한 창(PluginWindowGate)

    /** 닫기가 다른 플러그인 창의 일을 기다리는 한도. */
    private static final long CLOSE_WAIT_MS = 2_000L;

    /** 못 돌린 일이 있어 다음 동기화 때 전체 내용을 다시 보낸다. */
    private volatile boolean resync;

    /** 이 창의 칸을 한 번씩 읽어 뒤에 있는 플레이어 잠금을 문이 모으게 한다. */
    private void probe() {
        try (var held = owner.menuLock().hold()) {
            for (int i = 0; i < slots.size(); i++) hooks.slotItem(i);
        }
    }

    private boolean whole(Runnable body, long waitMs) { return PluginWindowGate.whole(this::probe, body, waitMs); }

    @Override
    public boolean runWhole(Runnable body) {
        if (whole(body, PluginWindowGate.CLICK_WAIT_MS)) return true;
        resync = true;
        return false;
    }

    @Override
    public void runClosing(Runnable body) {
        PluginWindowGate.beside(() -> {
            PluginWindowGate.remember(this);
            body.run();
        }, CLOSE_WAIT_MS);
    }

    // ------------------------------------------------------------------ 창 멤버

    @Override
    public void clicked(int slotIndex, int button, ClickType type, MenuPlayer player) {
        if (!PluginWindowGate.inWhole()) {   // 플러그인이 직접 부른 클릭
            runWhole(() -> clicked(slotIndex, button, type, player));
            return;
        }
        if (!enter(PluginMenuPort.H_CLICKED)) {
            super.clicked(slotIndex, button, type, player);
            return;
        }
        try {
            hooks.clicked(slotIndex, button, type.name(), api(player));
        } finally {
            leave(PluginMenuPort.H_CLICKED);
        }
    }

    @Override
    public void removed(MenuPlayer player) { runClosing(() -> remove(player)); }

    private void remove(MenuPlayer player) {
        if (!enter(PluginMenuPort.H_REMOVED)) {
            super.removed(player);
            return;
        }
        try {
            hooks.removed(api(player));
        } finally {
            leave(PluginMenuPort.H_REMOVED);
        }
    }

    @Override
    public void slotsChanged(Container container) {
        if (!(container instanceof ProxyContainer pc) || !enter(PluginMenuPort.H_SLOTS_CHANGED)) {
            super.slotsChanged(container);
            return;
        }
        try {
            hooks.slotsChanged(pc.no);
        } finally {
            leave(PluginMenuPort.H_SLOTS_CHANGED);
        }
    }

    @Override
    public boolean clickMenuButton(MenuPlayer player, int id) {
        if (!PluginWindowGate.inWhole()) {
            boolean[] out = new boolean[1];
            runWhole(() -> out[0] = clickMenuButton(player, id));
            return out[0];
        }
        if (!enter(PluginMenuPort.H_CLICK_MENU_BUTTON)) return super.clickMenuButton(player, id);
        try {
            return hooks.clickMenuButton(api(player), id);
        } finally {
            leave(PluginMenuPort.H_CLICK_MENU_BUTTON);
        }
    }

    /** 매 틱 동기화는 기다리지 않는다 — 누가 쓰는 중이면 다음 틱에 한다. */
    @Override
    public void broadcastChanges() {
        if (!PluginWindowGate.inWhole()) {
            whole(this::broadcastChanges, 0L);
            return;
        }
        if (resync) {
            resync = false;
            sendAllDataToRemote();
        }
        if (!enter(PluginMenuPort.H_BROADCAST_CHANGES)) {
            super.broadcastChanges();
            return;
        }
        try {
            hooks.broadcastChanges();
        } finally {
            leave(PluginMenuPort.H_BROADCAST_CHANGES);
        }
    }

    @Override
    public void broadcastFullState() {
        if (PluginWindowGate.inWhole()) super.broadcastFullState();
        else runWhole(super::broadcastFullState);
    }

    @Override
    public void sendAllDataToRemote() {
        if (PluginWindowGate.inWhole()) super.sendAllDataToRemote();
        else runWhole(super::sendAllDataToRemote);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        if (!enter(PluginMenuPort.H_CAN_TAKE_FOR_PICK_ALL)) return super.canTakeItemForPickAll(stack, slot);
        try {
            return hooks.canTakeItemForPickAll(out(stack), slotNo(slot));
        } finally {
            leave(PluginMenuPort.H_CAN_TAKE_FOR_PICK_ALL);
        }
    }

    @Override
    public boolean canDragTo(Slot slot) {
        if (!enter(PluginMenuPort.H_CAN_DRAG_TO)) return super.canDragTo(slot);
        try {
            return hooks.canDragTo(slotNo(slot));
        } finally {
            leave(PluginMenuPort.H_CAN_DRAG_TO);
        }
    }

    /** 바닐라 추상: 플러그인의 빠른 이동(남은 스택 — 서버 루프가 같은 아이템인 동안 다시 부른다). */
    @Override
    public ItemStack quickMoveStack(MenuPlayer player, int slotIndex) { return in(hooks.quickMoveStack(api(player), slotIndex)); }

    /** 바닐라 추상: 플러그인의 판정(InvSee++ 는 늘 참). */
    @Override
    public boolean stillValid(MenuPlayer player) { return hooks.stillValid(api(player)); }

    // ------------------------------------------------------------------ 칸·컨테이너

    /** 플러그인 Container 하나(번호로 갈고리에 묻는다). */
    private final class ProxyContainer implements Container {
        final int no;
        private final int size;

        ProxyContainer(int no, int size) {
            this.no = no;
            this.size = size;
        }

        @Override public int size() { return size; }

        @Override public ItemStack get(int index) { return in(hooks.containerItem(no, index)); }

        @Override public void set(int index, ItemStack stack) { hooks.containerSet(no, index, out(stack)); }

        @Override public ItemStack remove(int index, int amount) { return in(hooks.containerRemove(no, index, amount)); }

        @Override public ItemStack removeNoUpdate(int index) { return in(hooks.containerRemoveNoUpdate(no, index)); }

        @Override public void setChanged() { hooks.containerChanged(no); }

        @Override public boolean stillValid(MenuPlayer player) { return hooks.containerStillValid(no, api(player)); }

        @Override public int maxStackSize() { return hooks.containerMaxStackSize(no); }
    }

    /** 플러그인 Slot 하나: 서버 doClick 이 부르는 멤버를 모두 그 객체에 묻는다. 칸 번호는 addSlot 이 붙인 창 번호. */
    private final class ProxySlot extends Slot {
        ProxySlot(ProxyContainer container, int slot) { super(container, slot); }

        @Override public ItemStack getItem() { return in(hooks.slotItem(index)); }

        @Override public boolean hasItem() { return !getItem().isEmpty(); }

        @Override public void set(ItemStack stack) { hooks.slotSet(index, out(stack)); }

        @Override public void setByPlayer(ItemStack stack) { hooks.slotSetByPlayer(index, out(stack), null); }

        @Override public void setByPlayer(ItemStack newStack, ItemStack oldStack) { hooks.slotSetByPlayer(index, out(newStack), out(oldStack)); }

        /** 바닐라 제자리 개수 바꾸기(그 칸 스택 객체의 setCount) 뒤 setChanged — 서버 Slot 과 같은 순서. */
        @Override
        public void setCountInPlace(ItemStack stack) {
            hooks.slotSetCount(index, stack.count());
            setChanged();
        }

        @Override public void setChanged() { hooks.slotSetChanged(index); }

        @Override public int getMaxStackSize() { return hooks.slotMaxStackSize(index); }

        @Override public int getMaxStackSize(ItemStack stack) { return hooks.slotMaxStackSize(index, out(stack)); }

        @Override public ItemStack remove(int amount) { return in(hooks.slotRemove(index, amount)); }

        @Override public boolean mayPlace(ItemStack stack) { return hooks.slotMayPlace(index, out(stack)); }

        @Override public boolean mayPickup(MenuPlayer player) { return hooks.slotMayPickup(index, api(player)); }

        @Override public boolean isActive() { return hooks.slotIsActive(index); }

        @Override public boolean allowModification(MenuPlayer player) { return hooks.slotAllowModification(index, api(player)); }

        @Override public void onTake(MenuPlayer player, ItemStack stack) { hooks.slotOnTake(index, api(player), out(stack)); }

        @Override
        public Optional<ItemStack> tryRemove(int amount, int max, MenuPlayer player) {
            var r = hooks.slotTryRemove(index, amount, max, api(player));
            return r == null ? Optional.empty() : Optional.of(in(r));
        }

        @Override public ItemStack safeTake(int amount, int max, MenuPlayer player) { return in(hooks.slotSafeTake(index, amount, max, api(player))); }

        @Override public ItemStack safeInsert(ItemStack stack) { return safeInsert(stack, stack.count()); }

        @Override public ItemStack safeInsert(ItemStack stack, int amount) { return in(hooks.slotSafeInsert(index, out(stack), amount)); }

        @Override public void onQuickCraft(ItemStack picked, ItemStack original) { hooks.slotOnQuickCraft(index, out(picked), out(original)); }

        @Override protected void onSwapCraft(int count) { hooks.slotOnSwapCraft(index, count); }
    }
}
