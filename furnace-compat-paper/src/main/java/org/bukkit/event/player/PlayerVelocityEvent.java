package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.util.Vector;

/** 플레이어에게 속도 패킷을 보내기 직전(Bukkit PlayerVelocityEvent). 취소하면 보내지 않는다. */
public class PlayerVelocityEvent extends PlayerEvent implements Cancellable {

    private boolean cancel;
    private Vector velocity;

    public PlayerVelocityEvent(Player player, Vector velocity) {
        super(player);
        this.velocity = velocity;
    }

    @Override
    public boolean isCancelled() { return cancel; }

    @Override
    public void setCancelled(boolean cancel) { this.cancel = cancel; }

    /** 보낼 속도(Bukkit 은 사본이 아니라 들고 있는 값 그대로 준다). */
    public Vector getVelocity() { return velocity; }

    public void setVelocity(Vector velocity) { this.velocity = velocity; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
