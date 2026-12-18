// 비콘이 범위 안 플레이어에게 효과를 주기 직전(플레이어마다) 블록의 region 스레드에서 불린다.
// 취소하면 그 플레이어에게는 주지 않고, effect 를 바꾸면 바뀐 효과를 준다. primary 는 1차 효과인지(false 면 2차).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.MobEffect;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BeaconEffectEvent extends BlockEvent implements Cancellable {

    private final Player player;
    private final boolean primary;
    private MobEffect effect;
    private boolean cancelled;

    public BeaconEffectEvent(String world, BlockPos pos, Player player, MobEffect effect, boolean primary) {
        super(world, pos);
        this.player = player;
        this.effect = effect;
        this.primary = primary;
    }

    public Player player() { return player; }

    public MobEffect effect() { return effect; }

    public void setEffect(MobEffect effect) { this.effect = java.util.Objects.requireNonNull(effect, "effect"); }

    public boolean isPrimary() { return primary; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
