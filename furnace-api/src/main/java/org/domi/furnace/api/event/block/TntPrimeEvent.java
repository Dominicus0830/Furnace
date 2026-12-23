// TNT 블록에 불이 붙기 직전에 그 칸의 region 스레드에서 불린다(Paper TNTPrimeEvent 두 가지). 취소하면 점화하지 않는다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class TntPrimeEvent extends BlockEvent implements Cancellable {

    /** EXPLOSION 은 폭발이 블록을 부수기 직전(취소하면 TNT 가 남는다), EXPLODED 는 부순 뒤 점화 TNT 를 만들기 직전이다. */
    public enum Cause { FIRE, REDSTONE, PLAYER, EXPLOSION, EXPLODED, PROJECTILE, BLOCK_BREAK, DISPENSER }

    private final Cause cause;
    private final Entity entity;
    private final BlockPos source;
    private boolean cancelled;

    public TntPrimeEvent(String world, BlockPos pos, Cause cause, Entity entity, BlockPos source) {
        super(world, pos);
        this.cause = cause;
        this.entity = entity;
        this.source = source;
    }

    public Cause cause() { return cause; }

    /** 불을 붙인 엔티티(없으면 null). */
    public Entity entity() { return entity; }

    /** 불을 붙인 블록(신호·불·발사기, 없으면 null). */
    public BlockPos source() { return source; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
