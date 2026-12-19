// 플러그인이 NMS 로 만든 모루의 서버 짝(docs/roadmap/plugin-menus-2026-12-19.md 2~4장): 바닐라 모루 그대로 + 플러그인 재정의 갈고리 + 붙일 때 정하는 블록 매임.
package org.domi.furnace.server.port;

import org.domi.furnace.api.internal.port.PluginMenuPort;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.menu.AnvilMenu;
import org.domi.furnace.server.menu.BlockAccess;
import org.domi.furnace.server.menu.ClickType;
import org.domi.furnace.server.menu.Container;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.menu.Slot;

/**
 * 플러그인 모루. 각 갈고리 멤버는 재정의 비트가 켜졌으면 {@link PluginMenuPort.Hooks}(호환 → 플러그인 객체의 가상 호출), 아니면 서버 몸통이다.
 * {@code super*} 는 갈고리를 타지 않는 서버 몸통(플러그인의 {@code super.x()}). 모두 메뉴 잠금 안에서 불린다(바닐라처럼 한 창은 한 번에 한 스레드).
 */
public final class HookedAnvilMenu extends AnvilMenu {

    final org.domi.furnace.server.entity.Player owner;
    final int key;
    private final PluginMenuPort.Hooks hooks;
    /** 접근 자리(ContainerLevelAccess.create 의 칸, NULL 이면 null)와 그 월드가 플레이어 월드인가. */
    final int[] accessPos;
    final boolean accessInPlayerWorld;
    /** 붙일 때 정한 블록 매임(매였으면 접근 자리) — 그 전·매이지 않았으면 null. */
    private volatile int[] boundPos;
    private volatile boolean attachedOnce;

    HookedAnvilMenu(org.domi.furnace.server.entity.Player owner, int key, int containerId, Container playerInventory, MenuPlayer player, int[] accessPos,
                    boolean accessInPlayerWorld, BlockAccess access, PluginMenuPort.Hooks hooks) {
        super(containerId, playerInventory, player, accessPos, access);
        this.owner = owner;
        this.key = key;
        this.hooks = hooks;
        this.accessPos = accessPos;
        this.accessInPlayerWorld = accessInPlayerWorld;
    }

    private boolean hooked(int bit) { return (hooks.overrides() & bit) != 0; }

    /**
     * 처음 열린 창으로 붙일 때 한 번(검토 3 — 매임이 기본, checkReachable 거짓일 때만 풂): checkReachable 참 + 자리 있음 + 플레이어 월드면 블록 매인 창이다.
     * 그 칸에 모루가 없거나 멀면 다음 틱 유효성 판정(그 칸 region)이 닫는다 — Paper stillValid(블록·거리)와 같다. 나머지는 매이지 않은 창(클릭·닫기를 플레이어 쪽 메뉴 잠금에서).
     */
    void decideBinding() {
        if (attachedOnce) return;
        attachedOnce = true;
        if (checkReachable && accessPos != null && accessInPlayerWorld) boundPos = accessPos;
    }

    @Override public int[] containerBlockPos() { return boundPos; }

    /** 플러그인 컨테이너 번호(갈고리 인자). */
    private int containerNo(Container c) {
        if (c == inputSlots) return PluginMenuPort.CONTAINER_INPUT;
        if (c == resultSlots) return PluginMenuPort.CONTAINER_RESULT;
        return PluginMenuPort.CONTAINER_OTHER;
    }

    Container container(int no) {
        return switch (no) {
            case PluginMenuPort.CONTAINER_INPUT -> inputSlots;
            case PluginMenuPort.CONTAINER_RESULT -> resultSlots;
            default -> null;
        };
    }

    MenuPlayer menuPlayer() { return player; }

    private static org.domi.furnace.api.entity.Player api(MenuPlayer p) {
        var e = p == null ? null : p.entityPlayer();
        return e == null || !(e.apiHandle() instanceof org.domi.furnace.api.entity.Player h) ? null : h;
    }

    private int slotIndex(Slot s) { return s == null ? -1 : slots.indexOf(s); }

    // ------------------------------------------------------------------ 갈고리 자리

    @Override public void createResult() { if (hooked(PluginMenuPort.H_CREATE_RESULT)) hooks.createResult(); else super.createResult(); }

    public void superCreateResult() { super.createResult(); }

    @Override public void slotsChanged(Container c) { if (hooked(PluginMenuPort.H_SLOTS_CHANGED)) hooks.slotsChanged(containerNo(c)); else super.slotsChanged(c); }

    public void superSlotsChanged(Container c) { super.slotsChanged(c); }

    @Override public void removed(MenuPlayer p) { if (hooked(PluginMenuPort.H_REMOVED)) hooks.removed(api(p)); else super.removed(p); }

    public void superRemoved(MenuPlayer p) { super.removed(p); }

    @Override
    protected void clearContainer(MenuPlayer p, Container c) {
        if (hooked(PluginMenuPort.H_CLEAR_CONTAINER)) hooks.clearContainer(api(p), containerNo(c));
        else super.clearContainer(p, c);
    }

    public void superClearContainer(MenuPlayer p, Container c) { super.clearContainer(p, c); }

    @Override public boolean stillValid(MenuPlayer p) { return hooked(PluginMenuPort.H_STILL_VALID) ? hooks.stillValid(api(p)) : superStillValid(p); }

    /**
     * 서버 몸통: 매인 창은 서버 모루와 같다(블록·거리). 매이지 않은 창은 checkReachable 거짓이면 참(Paper), 자리가 없으면 참(Paper NULL.evaluate 기본값),
     * 자리가 있으면(붙인 뒤에 checkReachable 을 켠 경우) 거리만 본다(가정·차이 — 매이지 않은 창은 그 칸 주인 스레드가 아니라 블록을 읽지 않는다).
     */
    public boolean superStillValid(MenuPlayer p) {
        if (boundPos != null || !checkReachable) return super.stillValid(p);
        if (accessPos == null || !accessInPlayerWorld) return true;
        return p.distanceToSqr(accessPos[0], accessPos[1], accessPos[2]) < 8.5 * 8.5;
    }

    @Override
    public boolean mayPickup(MenuPlayer p, boolean hasStack) {
        return hooked(PluginMenuPort.H_MAY_PICKUP) ? hooks.mayPickup(api(p), hasStack) : super.mayPickup(p, hasStack);
    }

    public boolean superMayPickup(MenuPlayer p, boolean hasStack) { return super.mayPickup(p, hasStack); }

    @Override
    public void onTake(MenuPlayer p, ItemStack stack) {
        if (hooked(PluginMenuPort.H_ON_TAKE)) hooks.onTake(api(p), PortKinds.itemOut(stack));
        else super.onTake(p, stack);
    }

    public void superOnTake(MenuPlayer p, ItemStack stack) { super.onTake(p, stack); }

    @Override
    public ItemStack quickMoveStack(MenuPlayer p, int index) {
        if (!hooked(PluginMenuPort.H_QUICK_MOVE_STACK)) return super.quickMoveStack(p, index);
        var r = hooks.quickMoveStack(api(p), index);
        return r == null ? ItemStack.EMPTY : PortKinds.item(r, "AbstractContainerMenu#quickMoveStack");
    }

    public ItemStack superQuickMoveStack(MenuPlayer p, int index) { return super.quickMoveStack(p, index); }

    @Override public boolean setItemName(String name) { return hooked(PluginMenuPort.H_SET_ITEM_NAME) ? hooks.setItemName(name) : super.setItemName(name); }

    public boolean superSetItemName(String name) { return super.setItemName(name); }

    @Override
    public void clicked(int slotIndex, int button, ClickType type, MenuPlayer p) {
        if (hooked(PluginMenuPort.H_CLICKED)) hooks.clicked(slotIndex, button, type.name(), api(p));
        else super.clicked(slotIndex, button, type, p);
    }

    public void superClicked(int slotIndex, int button, ClickType type, MenuPlayer p) { super.clicked(slotIndex, button, type, p); }

    @Override
    protected boolean isValidBlock() {
        if (!hooked(PluginMenuPort.H_IS_VALID_BLOCK)) return super.isValidBlock();
        var region = org.domi.furnace.server.world.MenuBlockContext.current();
        int[] at = boundPos;
        if (region == null || at == null) return super.isValidBlock();   // 칸을 읽을 문맥이 없다(매이지 않은 창) — 서버 몸통(참)
        return hooks.isValidBlock(region.getBlock(at[0], at[1], at[2]));
    }

    /** 서버 몸통: 블록 매인 창은 그 칸 블록, 아니면 넘긴 상태 번호가 모루인가(Paper AnvilMenu.isValidBlock(state) = state.is(ANVIL)). */
    public boolean superIsValidBlock(int stateId, String blockName) {
        if (stateId < 0) return super.isValidBlock();
        return blockName != null && PluginMenus.ANVILS.contains(blockName);
    }

    @Override public void broadcastChanges() { if (hooked(PluginMenuPort.H_BROADCAST_CHANGES)) hooks.broadcastChanges(); else super.broadcastChanges(); }

    public void superBroadcastChanges() { super.broadcastChanges(); }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return hooked(PluginMenuPort.H_CAN_TAKE_FOR_PICK_ALL) ? hooks.canTakeItemForPickAll(PortKinds.itemOut(stack), slotIndex(slot))
                : super.canTakeItemForPickAll(stack, slot);
    }

    public boolean superCanTakeItemForPickAll(ItemStack stack, Slot slot) { return super.canTakeItemForPickAll(stack, slot); }

    @Override public boolean canDragTo(Slot slot) { return hooked(PluginMenuPort.H_CAN_DRAG_TO) ? hooks.canDragTo(slotIndex(slot)) : super.canDragTo(slot); }

    public boolean superCanDragTo(Slot slot) { return super.canDragTo(slot); }
}
