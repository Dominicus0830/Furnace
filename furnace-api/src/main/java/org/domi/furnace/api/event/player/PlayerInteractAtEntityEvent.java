// 플레이어가 엔티티의 한 지점을 오른쪽 클릭했을 때(interact 패킷의 INTERACT_AT) 그 엔티티를 가진 region 스레드에서 처리 전에 불린다(Paper PlayerInteractAtEntityEvent).
// 갑옷 거치대의 장비 바꾸기가 이 클릭에서 일어난다. 이어지는 일반 클릭은 PlayerInteractEntityEvent 다. 취소하면 아무 일도 일어나지 않고 클라이언트의 엔티티와 손 아이템을 되돌린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.math.Vector3d;

public final class PlayerInteractAtEntityEvent extends PlayerEvent implements Cancellable {

    private final Entity target;
    private final ItemStack item;
    private final boolean mainHand;
    private final Vector3d position;
    private boolean cancelled;

    public PlayerInteractAtEntityEvent(Player player, Entity target, ItemStack item, boolean mainHand, Vector3d position) {
        super(player);
        this.target = target;
        this.item = item;
        this.mainHand = mainHand;
        this.position = position;
    }

    /** 클릭한 엔티티(플레이어일 수 있다). */
    public Entity target() { return target; }

    /** 그 손에 든 아이템(빈 손이면 EMPTY). */
    public ItemStack item() { return item; }

    /** 주 손이면 참. */
    public boolean isMainHand() { return mainHand; }

    /** 클릭한 지점. 엔티티 위치에서 잰 상대 좌표다. */
    public Vector3d position() { return position; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
