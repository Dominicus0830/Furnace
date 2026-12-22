// 플레이어에게 표지판 편집 화면을 열어 주기 직전에 플레이어의 region 스레드에서 불린다(Paper PlayerOpenSignEvent, Bukkit PlayerSignOpenEvent). 취소하면 열리지 않는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerOpenSignEvent extends PlayerEvent implements Cancellable {

    private final BlockPos sign;
    private final boolean front;
    private final Cause cause;
    private boolean cancelled;

    public PlayerOpenSignEvent(Player player, BlockPos sign, boolean front, Cause cause) {
        super(player);
        this.sign = sign;
        this.front = front;
        this.cause = cause;
    }

    /** 표지판의 자리. */
    public BlockPos sign() { return sign; }

    /** 앞면이면 참, 뒷면이면 거짓. */
    public boolean front() { return front; }

    /** 여는 이유. */
    public Cause cause() { return cause; }

    /** PLACE = 표지판을 놓음, INTERACT = 놓인 표지판을 클릭, PLUGIN = 플러그인이 엶. */
    public enum Cause { PLACE, INTERACT, PLUGIN, UNKNOWN }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
