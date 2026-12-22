// 게임 모드가 바뀌기 직전에 바꾸는 쪽 스레드(명령 등)에서 불린다. 취소할 수 있다.
package org.domi.furnace.api.event.player;

import org.domi.furnace.api.entity.GameMode;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.text.Text;

public final class PlayerGameModeChangeEvent extends PlayerEvent implements Cancellable {

    /** 바꾸는 까닭(Paper PlayerGameModeChangeEvent.Cause 와 같은 이름). */
    public enum Cause {
        /** 플러그인이 {@link Player#setGameMode} 로. */
        PLUGIN,
        /** /gamemode 명령. */
        COMMAND,
        /** /defaultgamemode 명령(force-gamemode 가 켜져 있을 때). */
        DEFAULT_GAMEMODE,
        /** 하드코어에서 죽어 관전자가 됨. */
        HARDCORE_DEATH,
        /** 까닭을 적지 않고 만든 이벤트. */
        UNKNOWN
    }

    private final GameMode newGameMode;
    private final Cause cause;
    private Text cancelMessage;
    private boolean cancelled;

    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode) {
        this(player, newGameMode, Cause.UNKNOWN, null);
    }

    /** cancelMessage: 취소됐을 때 명령을 친 쪽에 보일 글(null 이면 없음 — 명령이 아닌 까닭에는 늘 null 로 시작한다). */
    public PlayerGameModeChangeEvent(Player player, GameMode newGameMode, Cause cause, Text cancelMessage) {
        super(player);
        this.newGameMode = newGameMode;
        this.cause = cause;
        this.cancelMessage = cancelMessage;
    }

    public GameMode newGameMode() { return newGameMode; }

    public Cause cause() { return cause; }

    /** 취소됐을 때 명령을 친 쪽에 보일 글. 까닭이 명령일 때만 쓰인다. */
    public Text cancelMessage() { return cancelMessage; }

    public void setCancelMessage(Text cancelMessage) { this.cancelMessage = cancelMessage; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
