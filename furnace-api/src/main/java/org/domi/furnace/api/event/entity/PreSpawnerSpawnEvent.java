// 스포너가 몹을 만들기 직전, 자리를 고른 순간 스포너의 region 스레드에서 불린다(Paper PreSpawnerSpawnEvent). 취소하면 이 한 마리를 건너뛰고, 스포너는 스폰한 것처럼 다음 주기를 기다린다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.world.Location;

public final class PreSpawnerSpawnEvent extends Event implements Cancellable {

    private final Location location;
    private final String type;
    private final CreatureSpawnEvent.SpawnReason reason;
    private final Location spawner;
    private boolean abortSpawn;
    private boolean cancelled;

    public PreSpawnerSpawnEvent(Location location, String type, CreatureSpawnEvent.SpawnReason reason, Location spawner, boolean abortSpawn) {
        this.location = location;
        this.type = type;
        this.reason = reason;
        this.spawner = spawner;
        this.abortSpawn = abortSpawn;
    }

    /** 스폰하려는 자리. */
    public Location location() { return location; }

    /** 스폰하려는 엔티티 종류(예: minecraft:zombie). */
    public String type() { return type; }

    /** 스폰 이유. */
    public CreatureSpawnEvent.SpawnReason reason() { return reason; }

    /** 스포너가 있는 칸. */
    public Location spawner() { return spawner; }

    /** 취소했을 때 이번 스폰 시도 전체를 그만둘 것인가. 거짓이면 이 한 마리만 건너뛰고 이어 간다. */
    public boolean abortSpawn() { return abortSpawn; }

    public void abortSpawn(boolean abortSpawn) { this.abortSpawn = abortSpawn; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
