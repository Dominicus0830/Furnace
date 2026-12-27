package org.bukkit.craftbukkit.inventory;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.InventoryView;
import org.domi.furnace.compat.nms.NmsContainerLinks;
import org.domi.furnace.compat.nms.NmsCraftContainerMenus;

/**
 * CraftBukkit CraftContainer: Bukkit 인벤토리를 NMS 창으로 감싼 것(플러그인이 직접 만들어 {@code containerMenu} 에 넣고 창 열기 패킷을 보낸다).
 * 칸과 시프트 클릭 규칙은 종류에 맞는 바닐라 창(delegate)의 것을 쓰고, 다른 플러그인 창처럼 넣는 순간 서버 창에 붙는다(NmsPluginMenus).
 */
public class CraftContainer extends AbstractContainerMenu {

    private final InventoryView view;
    private final InventoryType cachedType;
    private AbstractContainerMenu delegate;

    public CraftContainer(InventoryView view, Player player, int id) {
        super(getNotchInventoryType(view.getTopInventory()), id);
        this.view = view;
        this.cachedType = view.getType();
        Container top = ((CraftInventory) view.getTopInventory()).getInventory();
        setupSlots(top, (Inventory) ((CraftInventory) view.getBottomInventory()).getInventory(), player);
    }

    public CraftContainer(org.bukkit.inventory.Inventory inventory, Player player, int id) {
        this(new org.domi.furnace.compat.paper.CraftContainerView(inventory, player), player, id);
    }

    @Override
    public InventoryView getBukkitView() { return view; }

    public static MenuType getNotchInventoryType(org.bukkit.inventory.Inventory inventory) { return NmsContainerLinks.getNotchInventoryType(inventory); }

    private void setupSlots(Container top, Inventory bottom, Player player) {
        int[][] own = NmsCraftContainerMenus.ownSlots(cachedType);
        delegate = NmsCraftContainerMenus.delegate(cachedType, top, bottom);
        if (own == null) {
            if (delegate == null) return;   // CREATIVE 같은 종류: CraftBukkit 도 칸이 없는 창이다
            slots.addAll(delegate.slots);   // 칸 객체를 함께 쓴다(칸 번호가 같다)
            delegate.furnaceDataSlots().forEach(this::addDataSlot);
            return;
        }
        // 작업대·모루·대장장이 작업대는 결과를 셈하지 않게 칸만 놓는다. 시프트 클릭은 CraftBukkit 처럼 빈 바닐라 창에 맡긴다(대장장이는 맡길 창이 없다)
        for (int i = 0; i < own.length; i++) addSlot(new Slot(top, i, own[i][0], own[i][1]));
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(bottom, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(bottom, col, 8 + col * 18, 142));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) { return delegate != null ? delegate.quickMoveStack(player, slot) : ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player player) { return true; }

    @Override
    public MenuType<?> getType() { return getNotchInventoryType(view.getTopInventory()); }
}
