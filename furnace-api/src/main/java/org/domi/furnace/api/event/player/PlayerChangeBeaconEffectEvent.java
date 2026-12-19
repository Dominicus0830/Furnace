// 신호기 창에서 효과를 정할 때(Paper PlayerChangeBeaconEffectEvent). 지불 아이템이 있을 때만, 신호기 칸의 region 스레드에서 불린다.
// 효과는 효과 id 문자열(없으면 null). 취소하면 효과도 지불 소모도 없다. consumeItem 을 끄면 효과는 바뀌지만 지불 아이템은 남는다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class PlayerChangeBeaconEffectEvent extends PlayerEvent implements Cancellable {

    private final String world;
    private final BlockPos beacon;
    private String primary;
    private String secondary;
    private boolean consumeItem = true;
    private boolean cancelled;

    public PlayerChangeBeaconEffectEvent(Player player, String world, BlockPos beacon, String primary, String secondary) {
        super(player);
        this.world = world;
        this.beacon = beacon;
        this.primary = primary;
        this.secondary = secondary;
    }

    public String world() { return world; }

    public BlockPos beacon() { return beacon; }

    public String primary() { return primary; }

    public void primary(String primary) { this.primary = primary; }

    public String secondary() { return secondary; }

    public void secondary(String secondary) { this.secondary = secondary; }

    public boolean consumeItem() { return consumeItem; }

    public void consumeItem(boolean consumeItem) { this.consumeItem = consumeItem; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
