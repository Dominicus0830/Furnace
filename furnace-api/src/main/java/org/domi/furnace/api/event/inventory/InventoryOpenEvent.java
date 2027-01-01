// 창이 열리기 직전에 그 플레이어가 선 region 의 틱 스레드에서 불린다. 취소하면 열지 않는다. 블록 메뉴, 제작대, 플러그인 메뉴(Player#openMenu)에서 발화한다.
package org.domi.furnace.api.event.inventory;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.inventory.InventorySnapshot;

public final class InventoryOpenEvent extends InventoryEvent implements Cancellable {

    private boolean cancelled;
    private org.domi.furnace.api.text.Text titleOverride;
    private org.domi.furnace.api.inventory.Inventory opening;

    /** 열리려는 창의 위쪽 칸(읽고 쓸 수 있다, 이벤트가 도는 동안 그 스레드에서만). 없으면 null. */
    public org.domi.furnace.api.inventory.Inventory openingTop() { return opening; }

    public void openingTop(org.domi.furnace.api.inventory.Inventory opening) { this.opening = opening; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public InventoryOpenEvent(Player player, InventorySnapshot inventory) { super(player, inventory); }

    /** 열기 패킷에 쓸 제목 덮개(Paper InventoryOpenEvent#titleOverride). 없으면 null — 창 제목이 그대로 쓰인다. 말 인벤토리에는 효과가 없다(Paper 와 같다). */
    public org.domi.furnace.api.text.Text titleOverride() { return titleOverride; }

    /** 제목 덮개를 정하거나(null 이면) 지운다. 그 사람 화면에 보이는 제목만 바뀌고 창·메뉴의 제목은 그대로다. */
    public void titleOverride(org.domi.furnace.api.text.Text titleOverride) { this.titleOverride = titleOverride; }

    /** menu: 열리려는 플러그인 메뉴. */
    public InventoryOpenEvent(Player player, InventorySnapshot inventory, org.domi.furnace.api.menu.Menu menu) { super(player, inventory, menu); }
}
