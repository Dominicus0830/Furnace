// 명령을 읽다가 문법 오류(없는 명령·인자 오류)가 나면, 오류 문구를 보내기 직전에 전역 스레드에서 불린다(Paper UnknownCommandEvent).
// message 가 null 이면 아무 문구도 보내지 않는다. 구독자가 없으면 객체를 만들지 않는다.
package org.domi.furnace.api.event.server;

import org.domi.furnace.api.command.CommandSender;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.text.Text;

public final class UnknownCommandEvent extends Event {

    private final CommandSender sender;
    private final String commandLine;
    private Text message;

    public UnknownCommandEvent(CommandSender sender, String commandLine, Text message) {
        this.sender = sender;
        this.commandLine = commandLine;
        this.message = message;
    }

    public CommandSender sender() { return sender; }

    /** '/' 없는 명령 줄. */
    public String commandLine() { return commandLine; }

    /** 보낼 오류 문구(없으면 null). */
    public Text message() { return message; }

    public void message(Text message) { this.message = message; }
}
