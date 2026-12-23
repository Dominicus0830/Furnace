// 스포너가 만든 엔티티를 월드에 넣기 직전에 그 region 스레드에서 불린다. 취소하면 넣지 않고 스포너는 다음 차례를 기다린다.
// 뒤이어 CreatureSpawnEvent 같은 스폰 이벤트가 따로 불린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class SpawnerSpawnEvent extends EntityEvent implements Cancellable {

    private final String world;
    private final BlockPos spawner;
    private boolean cancelled;

    public SpawnerSpawnEvent(Entity entity, String world, BlockPos spawner) {
        super(entity);
        this.world = world;
        this.spawner = spawner;
    }

    /** 스포너가 있는 월드 키. */
    public String world() { return world; }

    /** 스포너 블록 좌표. 스포너 수레이면 null. */
    public BlockPos spawner() { return spawner; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
