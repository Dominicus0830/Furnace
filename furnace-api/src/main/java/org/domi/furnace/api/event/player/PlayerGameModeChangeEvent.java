// 게임 모드가 바뀌기 직전에 바꾸는 쪽 스레드(명령 등)에서 불린다. 취소할 수 있다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;

public final class PlayerGameModeChangeEvent extends PlayerEvent implements Cancellable {

    /** 바뀌는 까닭. */
    public enum Cause {
        /** 플러그인({@link Player#setGameMode}). */
        PLUGIN,
        /** /gamemode. */
        COMMAND,
        /** /defaultgamemode, 또는 force-gamemode 서버에 다른 모드로 접속. */
        DEFAULT_GAMEMODE,
        /** 하드코어 월드에서 죽은 뒤 되살아나 관전자가 될 때. */
        HARDCORE_DEATH,
        /** 까닭을 적지 않은 이벤트. */
        UNKNOWN
    }

    private final GameMode newGameMode;
    private final Cause cause;
    private boolean cancelled;

    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode) { this(player, newGameMode, Cause.UNKNOWN); }

    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode, Cause cause) {
        super(player);
        this.newGameMode = newGameMode;
        this.cause = java.util.Objects.requireNonNull(cause, "cause");
    }

    public Cause cause() { return cause; }

    public GameMode newGameMode() { return newGameMode; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
