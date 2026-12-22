package org.bukkit.event.player;

import org.jetbrains.annotations.NotNull;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;

public class PlayerGameModeChangeEvent extends PlayerEvent implements Cancellable {

    private boolean cancelled;
    private final GameMode newGameMode;
    private final Cause cause;
    private net.kyori.adventure.text.Component cancelMessage;

    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode) {
        this(player, newGameMode, Cause.UNKNOWN, null);
    }

    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode, Cause cause, net.kyori.adventure.text.Component cancelMessage) {
        super(player);
        this.newGameMode = newGameMode;
        this.cause = cause;
        this.cancelMessage = cancelMessage;
    }

    public GameMode getNewGameMode() { return newGameMode; }

    public Cause getCause() { return cause; }

    /** 취소됐을 때 명령을 친 쪽에 보일 글(명령이 아닌 까닭이면 쓰이지 않는다). */
    public net.kyori.adventure.text.Component cancelMessage() { return cancelMessage; }

    public void cancelMessage(net.kyori.adventure.text.Component message) { this.cancelMessage = message; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    private static final HandlerList handlers = new HandlerList();

    @Override
    public HandlerList getHandlers() { return handlers; }

    public static HandlerList getHandlerList() { return handlers; }

    public enum Cause {

        /**
         * A plugin changed the player's gamemode with
         * {@link Player#setGameMode(GameMode)}.
         */
        PLUGIN,

        /**
         * The {@code /gamemode} command was used.
         */
        COMMAND,

        /**
         * A player had their gamemode changed as a result of
         * the {@code /defaultgamemode} command, or they joined
         * with a gamemode that was not the default gamemode and
         * {@code force-gamemode} in {@code server.properties} is set to true.
         */
        DEFAULT_GAMEMODE,

        /**
         * When the player dies in a hardcore world and has their gamemode
         * changed to {@link GameMode#SPECTATOR}.
         */
        HARDCORE_DEATH,

        /**
         * This cause is only used if a plugin fired their own
         * {@link PlayerGameModeChangeEvent} and did not include a
         * cause. Can usually be ignored.
         */
        UNKNOWN,
    }
}
