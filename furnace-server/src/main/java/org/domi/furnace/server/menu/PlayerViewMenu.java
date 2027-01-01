// 플러그인이 다른 플레이어의 인벤토리를 열어 보는 창(Paper openInventory(player.getInventory()) — 9×4, 첫 줄이 핫바). 두 플레이어가 같은 칸을 만지므로
// 클릭은 대상 플레이어의 region 스레드에서(그쪽 줍기·사망 떨구기와 겹치지 않게), PluginWindowGate 로 두 사람의 메뉴 잠금을 모두 쥐고 돈다.
package org.domi.furnace.server.menu;

import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.PlayerInventory;

public final class PlayerViewMenu extends ChestMenu {

    private final Player viewer;
    private final Player target;
    /** 못 돌린 일이 있어 다음 동기화 때 전체 내용을 다시 보낸다. */
    private volatile boolean resync;

    public PlayerViewMenu(int containerId, Player viewer, Player target, MenuPlayer opener) {
        super("minecraft:generic_9x4", containerId, viewer.inventoryMenu().inventoryContainer(), new View(target), 4, null, opener);
        this.viewer = viewer;
        this.target = target;
        PluginWindowGate.markUsed();
    }

    public Player target() { return target; }

    /** 두 플레이어의 잠금을 문이 모으게 한다. */
    private void probe() {
        try (var held = viewer.menuLock().hold()) {
            for (int i = 0; i < slots.size(); i++) slots.get(i).getItem();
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
    public void runClosing(Runnable body) { PluginWindowGate.beside(body, 2_000L); }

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
        super.broadcastChanges();
    }

    /** 제 인벤토리를 열면 위아래가 같은 칸이라 빠른 이동이 스택을 제 자신에 합친다(복사·소실) — 막는다. */
    @Override
    public ItemStack quickMoveStack(MenuPlayer player, int index) {
        return target == viewer ? ItemStack.EMPTY : super.quickMoveStack(player, index);
    }

    /** 대상의 주 인벤토리 36칸(Inventory 번호 순). */
    private static final class View implements Container {
        private final Player target;

        View(Player target) { this.target = target; }

        private static int slot(int i) { return PlayerInventory.windowSlot(i); }

        @Override public int size() { return 36; }

        @Override public ItemStack get(int i) { return target.inventory().get(slot(i)); }

        @Override public void set(int i, ItemStack s) { target.inventory().set(slot(i), s); }

        @Override public ItemStack remove(int i, int amount) {
            ItemStack cur = get(i);
            if (cur.isEmpty() || amount <= 0) return ItemStack.EMPTY;
            int n = Math.min(amount, cur.count());
            set(i, cur.withCount(cur.count() - n));
            return cur.withCount(n);
        }

        @Override public ItemStack removeNoUpdate(int i) {
            ItemStack cur = get(i);
            set(i, ItemStack.EMPTY);
            return cur;
        }

        @Override public void setChanged() { }

        /** 대상이 나가면 그 사람의 저장이 끝난 뒤의 칸을 만질 수 없다. */
        @Override public boolean stillValid(MenuPlayer player) { return !target.isDisconnected(); }
    }
}
