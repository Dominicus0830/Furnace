package org.bukkit.event.player;

import org.bukkit.Input;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;

/** 플레이어가 누르는 키가 바뀔 때. */
public class PlayerInputEvent extends PlayerEvent {

    private final Input input;

    public PlayerInputEvent(Player player, Input input) {
        super(player);
        this.input = input;
    }

    public Input getInput() { return input; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
