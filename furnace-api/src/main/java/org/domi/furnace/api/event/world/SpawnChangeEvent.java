// 월드 스폰 위치가 바뀐 직후(/setworldspawn, World#setSpawnLocation) 접속자에게 알리기 전에 불린다(Bukkit SpawnChangeEvent). 위치가 그대로면 부르지 않는다. 취소할 수 없다.
package org.domi.furnace.api.event.world;

import org.domi.furnace.api.world.Location;

public final class SpawnChangeEvent extends WorldEvent {

    private final Location previous;

    public SpawnChangeEvent(String world, Location previous) {
        super(world);
        this.previous = previous;
    }

    /** 바뀌기 전의 스폰 위치. */
    public Location previousLocation() { return previous; }
}
