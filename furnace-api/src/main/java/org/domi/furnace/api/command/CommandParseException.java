// 명령 읽기·실행 중의 문법 오류(Brigadier CommandSyntaxException 과 같은 뜻). 서버는 바닐라와 같은 빨간 오류 줄과
// 입력이 있으면 "...<--[HERE]" 위치 줄을 보인다. 그 밖의 예외는 "명령 실행 중 오류" 로 처리된다.
package org.domi.furnace.api.command;

import org.domi.furnace.api.text.Text;

public class CommandParseException extends RuntimeException {

    private final Text text;
    private final String input;
    private final int cursor;

    /** 위치 없는 오류. */
    public CommandParseException(Text message) { this(message, null, -1); }

    /** input 의 cursor 자리에서 난 오류(cursor 가 음수면 위치 없음). */
    public CommandParseException(Text message, String input, int cursor) {
        super(message.toString(), null, false, false);
        this.text = message;
        this.input = input;
        this.cursor = cursor;
    }

    public Text text() { return text; }

    /** 오류가 난 입력(없으면 null). */
    public String input() { return input; }

    /** 오류 위치(없으면 -1). */
    public int cursor() { return cursor; }
}
