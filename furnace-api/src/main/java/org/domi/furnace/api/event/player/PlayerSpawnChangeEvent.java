// 리스폰 지점이 바뀌기 직전의 1단계(Bukkit PlayerSpawnChangeEvent). 모든 처리기가 끝난 뒤 그 결과(자리·강제·취소)를 이어받아
// PlayerSetSpawnEvent 가 불린다 — 최종 결정은 그쪽이다. 지점을 지우는 변경(죽은 뒤 리스폰 블록이 없어짐 등)은 newSpawn 이 null.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.Location;

public final class PlayerSpawnChangeEvent extends PlayerEvent implements Cancellable {

    /** 바뀐 까닭(Bukkit 과 같은 이름). RESET 은 죽은 뒤 리스폰 블록이 없어 지점을 지울 때. */
    public enum Cause { COMMAND, BED, RESPAWN_ANCHOR, PLUGIN, RESET, UNKNOWN }

    private final Cause cause;
    private Location newSpawn;
    private boolean forced;
    private boolean cancelled;

    public PlayerSpawnChangeEvent(Player player, Location newSpawn, boolean forced, Cause cause) {
        super(player);
        this.newSpawn = newSpawn;
        this.forced = forced;
        this.cause = cause;
    }

    public Cause cause() { return cause; }

    /** 새 리스폰 지점(칸 좌표, yaw = 리스폰 각도). null 이면 지운다. */
    public Location newSpawn() { return newSpawn; }

    public void setNewSpawn(Location newSpawn) { this.newSpawn = newSpawn; }

    /** 리스폰 블록(침대·정박기)이 없어도 그 자리에 되살아나는가. */
    public boolean isForced() { return forced; }

    public void setForced(boolean forced) { this.forced = forced; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
