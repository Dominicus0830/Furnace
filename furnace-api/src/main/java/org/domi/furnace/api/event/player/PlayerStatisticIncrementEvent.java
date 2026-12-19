// 플레이어 통계가 늘어날 때(Bukkit PlayerStatisticIncrementEvent). 이동·시간 같은 잦은 통계는 호환 계층이 거른다.
// stat 은 "minecraft:커스텀" 또는 "minecraft:종류:값". 취소하면 통계는 그대로다. 플레이어를 소유한 region 스레드에서 불린다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerStatisticIncrementEvent extends PlayerEvent implements Cancellable {

    private final String stat;
    private final int initialValue;
    private final int newValue;
    private boolean cancelled;

    public PlayerStatisticIncrementEvent(Player player, String stat, int initialValue, int newValue) {
        super(player);
        this.stat = stat;
        this.initialValue = initialValue;
        this.newValue = newValue;
    }

    public String stat() { return stat; }

    public int initialValue() { return initialValue; }

    public int newValue() { return newValue; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
