package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/** Paper: 경험치 구슬 줍기 쿨다운이 바뀌기 직전(구슬 줍기·플러그인). 틱마다 줄어드는 것에는 불리지 않는다. */
public class PlayerExpCooldownChangeEvent extends PlayerEvent {

    private static final HandlerList handlers = new HandlerList();

    private final ChangeReason reason;
    private int newCooldown;

    public PlayerExpCooldownChangeEvent(@NotNull Player player, int newCooldown, @NotNull ChangeReason reason) {
        super(player);
        this.newCooldown = newCooldown;
        this.reason = reason;
    }

    @NotNull
    public ChangeReason getReason() { return reason; }

    public int getNewCooldown() { return newCooldown; }

    public void setNewCooldown(int newCooldown) { this.newCooldown = newCooldown; }

    @NotNull
    @Override
    public HandlerList getHandlers() { return handlers; }

    @NotNull
    public static HandlerList getHandlerList() { return handlers; }

    public enum ChangeReason {
        PICKUP_ORB,
        PLUGIN
    }
}
