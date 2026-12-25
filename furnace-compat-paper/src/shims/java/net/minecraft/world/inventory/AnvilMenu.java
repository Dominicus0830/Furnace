package net.minecraft.world.inventory;

/**
 * 모루 창(docs/roadmap/plugin-menus-2026-12-19.md). 서버가 연 모루의 보기이거나, 플러그인이 만든 모루(AnvilGUI 꼴 — 서버 모루 짝을 함께 만든다).
 * 필드 {@code itemName}·{@code repairItemCountCost}·{@code maximumRepairCost}·{@code bypassEnchantmentLevelRestriction}·{@code cost} 는 필드 리다이렉트로
 * 그 서버 모루의 값이다(containers.spec). 이 클래스의 몸통은 서버 몸통이다 — 플러그인의 {@code super.createResult()} 는 서버 모루의 결과 계산.
 */
class AnvilMenu {

    /** Paper 생성자: 자리 없는 접근(ContainerLevelAccess.NULL). */
    public AnvilMenu(int containerId, net.minecraft.world.entity.player.Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    /** Paper 생성자(플러그인이 만든 모루): 그 인벤토리 주인의 서버 모루를 짝으로 만든다. */
    public AnvilMenu(int containerId, net.minecraft.world.entity.player.Inventory playerInventory, ContainerLevelAccess context) {
        super(MenuType.furnaceOf("minecraft:anvil"), containerId, playerInventory, context, null);
    }

    /** 비용 칸 보기(Paper {@code cost} 필드 리다이렉트가 늘 이 객체를 준다). */
    private DataSlot furnaceCost;

    /** 호환 모듈 전용 — 서버 비용 칸에 묶인 DataSlot(처음 읽을 때 만든다). */
    public final synchronized DataSlot furnaceCostSlot() {
        if (furnaceCost == null) furnaceCost = org.domi.furnace.compat.nms.NmsPluginMenus.newCostSlot(this);
        return furnaceCost;
    }

    /** Paper Bukkit 보기(짝 모루는 늘 같은 객체). */
    private org.bukkit.craftbukkit.inventory.view.CraftAnvilView furnaceView;

    private org.domi.furnace.api.entity.Player furnaceOwner() { return furnacePortPlayer(); }

    private static org.domi.furnace.api.internal.port.PluginMenuPort furnacePort() { return org.domi.furnace.compat.nms.NmsPluginMenus.port(); }

    private static org.domi.furnace.api.entity.Player furnaceWho(net.minecraft.world.entity.player.Player who) {
        if (!(who instanceof net.minecraft.server.level.ServerPlayer sp) || sp.furnaceDetached()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AnvilMenu", "an anvil action needs a connected player");
        }
        return sp.getBukkitEntity().furnaceHandle();
    }

    /** 바닐라 결과 계산(서버 모루 — 짝이면 갈고리를 타지 않는 서버 몸통, 결과 칸·비용·PrepareAnvilEvent). */
    public void createResult() { furnacePort().superCreateResult(furnaceOwner(), furnacePortContainerId()); }

    /** 바닐라 이름 바꾸기(50자 넘으면 거짓, 바뀌면 결과 다시 계산). */
    public boolean setItemName(String name) {
        if (furnacePaired()) return furnacePort().superSetItemName(furnaceOwner(), furnacePortContainerId(), name);
        return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AnvilMenu$setItemName(this, name);
    }

    public int getCost() { return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AnvilMenu$getCost(this); }

    protected boolean mayPickup(net.minecraft.world.entity.player.Player player, boolean present) {
        if (furnacePaired()) return furnacePort().superMayPickup(furnaceOwner(), furnacePortContainerId(), furnaceWho(player), present);
        return org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AnvilMenu$mayPickup(this, player, present);
    }

    protected void onTake(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack stack) {
        if (furnacePaired()) furnacePort().superOnTake(furnaceOwner(), furnacePortContainerId(), furnaceWho(player), stack.furnaceValue());
        else org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AnvilMenu$onTake(this, player, stack);
    }

    /** Paper: 그 블록이 모루인가(state.is(BlockTags.ANVIL)). */
    protected boolean isValidBlock(net.minecraft.world.level.block.state.BlockState state) {
        return furnacePort().superIsValidBlock(furnaceOwner(), furnacePortContainerId(), state == null ? -1 : state.furnaceStateId());
    }

    /** Paper: 이 모루의 Bukkit 보기. 짝 모루는 늘 같은 객체(칸·이름·비용을 서버 모루에서 바로 읽고 쓴다), 서버가 연 모루의 보기는 지금 열린 창일 때 그 창. */
    @Override
    public synchronized org.bukkit.craftbukkit.inventory.view.CraftAnvilView getBukkitView() {
        if (furnacePaired()) {
            if (furnaceView == null) furnaceView = org.domi.furnace.compat.nms.NmsPluginMenus.anvilView(this, furnaceToken());
            return furnaceView;
        }
        if (super.getBukkitView() instanceof org.bukkit.craftbukkit.inventory.view.CraftAnvilView v) return v;
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AnvilMenu#getBukkitView", "the open window of the player is not an anvil");
    }

    // 갈고리가 부르는 다리(protected 멤버의 가상 호출 — 재정의가 있으면 재정의)
    public final void furnaceHookClearContainer(net.minecraft.world.entity.player.Player who, net.minecraft.world.Container container) { clearContainer(who, container); }

    public final boolean furnaceHookMayPickup(net.minecraft.world.entity.player.Player who, boolean present) { return mayPickup(who, present); }

    public final void furnaceHookOnTake(net.minecraft.world.entity.player.Player who, net.minecraft.world.item.ItemStack stack) { onTake(who, stack); }

    public final boolean furnaceHookIsValidBlock(net.minecraft.world.level.block.state.BlockState state) { return isValidBlock(state); }

    // 서버 창이 가상 호출하는 멤버: 이 몸통은 서버 몸통이다(짝이면 갈고리를 타지 않는 super 길, 서버가 연 창의 보기면 그 창)

    public void slotsChanged(net.minecraft.world.Container container) {
        if (furnacePaired()) {
            int no = furnaceContainerNo(container);
            // 이 창의 입력·결과 칸이 아닌 컨테이너(createContainer 로 새로 만든 것 등): Paper 는 바뀐 칸 알리기만 한다
            if (no == org.domi.furnace.api.internal.port.PluginMenuPort.CONTAINER_OTHER) broadcastChanges();
            else furnacePort().superSlotsChanged(furnaceOwner(), furnacePortContainerId(), no);
        } else org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.AbstractContainerMenu$slotsChanged(this, container);
    }

    public void removed(net.minecraft.world.entity.player.Player player) {
        if (furnacePaired()) furnacePort().superRemoved(furnaceOwner(), furnacePortContainerId(), furnaceWho(player));
        else org.domi.furnace.compat.nms.port.gen.ItemInventoryPorts.ItemCombinerMenu$removed(this, player);
    }

    /** 바닐라: 컨테이너 내용을 플레이어에게 돌려준다. 짝이면 그 입력·결과 칸을 서버가 돌려준다. 서버가 연 창은 서버가 닫을 때 스스로 한다. */
    protected void clearContainer(net.minecraft.world.entity.player.Player player, net.minecraft.world.Container container) {
        if (!furnacePaired()) {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("AbstractContainerMenu#clearContainer", "the server's own window returns its items when it closes");
        }
        furnacePort().superClearContainer(furnaceOwner(), furnacePortContainerId(), furnaceWho(player), furnaceContainerNo(container));
    }

    @Override
    public boolean stillValid(net.minecraft.world.entity.player.Player player) {
        if (furnacePaired()) return furnacePort().superStillValid(furnaceOwner(), furnacePortContainerId(), furnaceWho(player));
        return super.stillValid(player);
    }

    @Override
    public net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) {
        if (!furnacePaired()) return super.quickMoveStack(player, slot);
        var r = furnacePort().superQuickMoveStack(furnaceOwner(), furnacePortContainerId(), furnaceWho(player), slot);
        return r.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(r, r.amount());
    }

    @Override
    public void broadcastChanges() {
        if (furnacePaired()) furnacePort().superBroadcastChanges(furnaceOwner(), furnacePortContainerId());
        else super.broadcastChanges();
    }

    /** 바닐라 클릭 처리(서버 창이 한다 — 짝은 갈고리를 타지 않는 서버 몸통). */
    public void clicked(int slot, int button, ClickType type, net.minecraft.world.entity.player.Player player) {
        furnacePort().superClicked(furnaceOwner(), furnacePortContainerId(), slot, button, type.name(), furnaceWho(player));
    }

    public boolean canTakeItemForPickAll(net.minecraft.world.item.ItemStack stack, Slot slot) {
        return furnacePort().superCanTakeItemForPickAll(furnaceOwner(), furnacePortContainerId(), stack.furnaceValue(), slot.index);
    }

    public boolean canDragTo(Slot slot) { return furnacePort().superCanDragTo(furnaceOwner(), furnacePortContainerId(), slot.index); }
}
