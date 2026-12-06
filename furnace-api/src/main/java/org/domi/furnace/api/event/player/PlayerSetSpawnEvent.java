// 리스폰 지점이 바뀌기 직전의 2단계(Paper PlayerSetSpawnEvent). PlayerSpawnChangeEvent 의 결과(자리·강제·취소 여부)로 시작하고,
// 이 이벤트가 끝난 값이 그대로 적용된다: 취소면 그대로 두고, location 이 null 이면 지점을 지우고, 알림이 켜져 있고 notification 이 있으면 그 글을 보낸다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.api.world.Location;

public final class PlayerSetSpawnEvent extends PlayerEvent implements Cancellable {

    /** 바뀐 까닭(Paper 와 같은 이름). PLAYER_RESPAWN 은 죽은 뒤 리스폰 블록이 없어 지점을 지울 때. */
    public enum Cause { BED, RESPAWN_ANCHOR, PLAYER_RESPAWN, COMMAND, PLUGIN, UNKNOWN }

    private final Cause cause;
    private Location location;
    private boolean forced;
    private boolean notifyPlayer;
    private Text notification;
    private boolean cancelled;

    public PlayerSetSpawnEvent(Player player, Cause cause, Location location, boolean forced, boolean notifyPlayer, Text notification) {
        super(player);
        this.cause = cause;
        this.location = location;
        this.forced = forced;
        this.notifyPlayer = notifyPlayer;
        this.notification = notification;
    }

    public Cause cause() { return cause; }

    /** 새 리스폰 지점(칸 좌표, yaw = 리스폰 각도). null 이면 지운다. */
    public Location location() { return location; }

    public void setLocation(Location location) { this.location = location; }

    public boolean isForced() { return forced; }

    public void setForced(boolean forced) { this.forced = forced; }

    /** 플레이어에게 알릴지(바닐라 "리스폰 지점 설정됨" — 같은 칸으로 다시 정하면 처음부터 false). */
    public boolean notifyPlayer() { return notifyPlayer; }

    public void setNotifyPlayer(boolean notifyPlayer) { this.notifyPlayer = notifyPlayer; }

    /** 알릴 글(null 이면 알리지 않는다). */
    public Text notification() { return notification; }

    public void setNotification(Text notification) { this.notification = notification; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
