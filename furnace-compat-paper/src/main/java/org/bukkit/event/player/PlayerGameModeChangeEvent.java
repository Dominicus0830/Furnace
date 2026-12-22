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

    /** 까닭 없이 만든 이벤트는 {@link Cause#UNKNOWN}, 취소 문구 없음(Paper 와 같다). */
    @Deprecated
    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode) { this(player, newGameMode, Cause.UNKNOWN, null); }

    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode, Cause cause, net.kyori.adventure.text.Component cancelMessage) {
        super(player);
        this.newGameMode = newGameMode;
        this.cause = cause;
        this.cancelMessage = cancelMessage;
    }

    public Cause getCause() { return cause; }

    /** 명령으로 바꾸다 취소됐을 때의 문구. 명령(COMMAND·DEFAULT_GAMEMODE)이 아니면 null. */
    public net.kyori.adventure.text.Component cancelMessage() { return cancelMessage; }

    public void cancelMessage(net.kyori.adventure.text.Component message) { this.cancelMessage = message; }

    public GameMode getNewGameMode() { return newGameMode; }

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
