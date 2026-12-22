// 잠을 오래 안 잔 플레이어 위에 팬텀을 만들기 직전, 한 마리마다 그 플레이어의 region 스레드에서 불린다(Paper PhantomPreSpawnEvent).
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.world.Location;

public final class PhantomPreSpawnEvent extends Event implements Cancellable {

    private final Location location;
    private final String type;
    private final CreatureSpawnEvent.SpawnReason reason;
    private final Entity target;
    private boolean abortSpawn;
    private boolean cancelled;

    public PhantomPreSpawnEvent(Location location, String type, CreatureSpawnEvent.SpawnReason reason, Entity target, boolean abortSpawn) {
        this.location = location;
        this.type = type;
        this.reason = reason;
        this.target = target;
        this.abortSpawn = abortSpawn;
    }

    /** 스폰하려는 자리. */
    public Location location() { return location; }

    /** 스폰하려는 엔티티 종류(예: minecraft:zombie). */
    public String type() { return type; }

    /** 스폰 이유. */
    public CreatureSpawnEvent.SpawnReason reason() { return reason; }

    /** 팬텀을 부른 플레이어. */
    public Entity target() { return target; }

    /** 취소했을 때 이번 스폰 시도 전체를 그만둘 것인가. 거짓이면 이 한 마리만 건너뛰고 이어 간다. */
    public boolean abortSpawn() { return abortSpawn; }

    public void abortSpawn(boolean abortSpawn) { this.abortSpawn = abortSpawn; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
