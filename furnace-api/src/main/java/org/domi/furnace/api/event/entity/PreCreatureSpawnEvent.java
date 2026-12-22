// 몹을 만들기도 전에, 스폰하려고 자리를 고른 순간 그 자리의 region 스레드에서 불린다(Paper PreCreatureSpawnEvent). 자연 스폰(자리 검사보다 앞), 스폰 알, 발사기, 양동이, 떠돌이 상인, 지옥문의 좀비화 피글린, 마을 철 골렘, 워든이 부른다.
// 몹을 만들지 않으므로 CreatureSpawnEvent 를 취소하는 것보다 싸다. 이 이벤트 뒤에도 자리 검사에서 떨어져 스폰하지 않을 수 있다.
package org.domi.furnace.api.event.entity;

import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.world.Location;

public final class PreCreatureSpawnEvent extends Event implements Cancellable {

    private final Location location;
    private final String type;
    private final CreatureSpawnEvent.SpawnReason reason;
    private boolean abortSpawn;
    private boolean cancelled;

    public PreCreatureSpawnEvent(Location location, String type, CreatureSpawnEvent.SpawnReason reason, boolean abortSpawn) {
        this.location = location;
        this.type = type;
        this.reason = reason;
        this.abortSpawn = abortSpawn;
    }

    /** 스폰하려는 자리. */
    public Location location() { return location; }

    /** 스폰하려는 엔티티 종류(예: minecraft:zombie). */
    public String type() { return type; }

    /** 스폰 이유. */
    public CreatureSpawnEvent.SpawnReason reason() { return reason; }

    /** 취소했을 때 이번 스폰 시도 전체를 그만둘 것인가. 거짓이면 이 한 마리만 건너뛰고 이어 간다. */
    public boolean abortSpawn() { return abortSpawn; }

    public void abortSpawn(boolean abortSpawn) { this.abortSpawn = abortSpawn; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
