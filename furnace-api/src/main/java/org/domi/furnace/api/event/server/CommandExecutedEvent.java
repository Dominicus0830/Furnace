// 명령 실행이 끝난 뒤 전역 스레드에서 불린다. 문법 오류로 실행되지 않은 명령은 부르지 않는다(UnknownCommandEvent). 알림용이다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Event;

public final class CommandExecutedEvent extends Event {

    private final String senderName;
    private final Player player;
    private final String command;
    private final boolean success;
    private final int result;

    public CommandExecutedEvent(String senderName, Player player, String command, boolean success, int result) {
        this.senderName = senderName;
        this.player = player;
        this.command = command;
        this.success = success;
        this.result = result;
    }

    public String senderName() { return senderName; }

    /** 보낸 플레이어. 콘솔·명령 블록이면 null. */
    public Player player() { return player; }

    /** 앞의 / 를 뺀 명령줄. */
    public String command() { return command; }

    public boolean success() { return success; }

    /** 명령의 결과 값(바닐라 result). */
    public int result() { return result; }
}
