// 모루를 쓰다가 모루 블록이 손상되기 직전(결과를 꺼낼 때 12% 확률, 만들기 모드 제외)에 메뉴를 처리하는 스레드에서 불린다.
// damageState 는 손상된 뒤 모루의 모양이다(멀쩡하면 금 간 모루, 금 간 모루면 많이 손상된 모루, 많이 손상된 모루면 BROKEN). 바꾸면 그 모양이 된다. 취소하면 손상도 소리도 없다.
package org.domi.furnace.api.event.inventory;

import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.inventory.InventorySnapshot;

public final class AnvilDamagedEvent extends InventoryEvent implements Cancellable {

    /** 모루 블록의 손상 정도. BROKEN 이면 블록이 사라진다. */
    public enum DamageState { FULL, CHIPPED, DAMAGED, BROKEN }

    private DamageState damageState;
    private boolean cancelled;

    public AnvilDamagedEvent(Player player, InventorySnapshot inventory, DamageState damageState) {
        super(player, inventory);
        this.damageState = Objects.requireNonNull(damageState, "damageState");
    }

    public DamageState damageState() { return damageState; }

    public void setDamageState(DamageState damageState) { this.damageState = Objects.requireNonNull(damageState, "damageState"); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
