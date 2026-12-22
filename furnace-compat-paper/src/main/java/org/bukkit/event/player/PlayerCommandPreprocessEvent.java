package org.bukkit.event.player;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class PlayerCommandPreprocessEvent extends PlayerEvent implements Cancellable {

    private boolean cancel;
    private String message;
    private final java.util.Set<Player> recipients;

    public PlayerCommandPreprocessEvent(Player player, String message) {
        this(player, message, new java.util.HashSet<>(player.getServer().getOnlinePlayers()));
    }

    public PlayerCommandPreprocessEvent(Player player, String message, java.util.Set<Player> recipients) {
        super(player);
        this.recipients = recipients;
        this.message = message;
    }

    /** Bukkit(deprecated): 이 명령을 받을 사람들 — 바꿔도 명령 처리에는 쓰이지 않는다(Paper 와 같다). */
    @Deprecated
    public java.util.Set<Player> getRecipients() { return recipients; }

    /** Bukkit(deprecated): 명령을 칠 사람을 바꾼다. */
    @Deprecated
    public void setPlayer(Player player) {
        if (player == null) throw new IllegalArgumentException("Player cannot be null");
        this.player = player;
    }

    /** 앞에 '/' 가 붙은 명령 줄. */
    public String getMessage() { return message; }

    public void setMessage(String command) {
        if (command == null) throw new IllegalArgumentException("Command cannot be null");
        if (command.isEmpty()) throw new IllegalArgumentException("Command cannot be empty");
        this.message = command;
    }

    @Override
    public boolean isCancelled() { return cancel; }

    @Override
    public void setCancelled(boolean cancel) { this.cancel = cancel; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }
}
