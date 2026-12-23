// 서버가 스스로 넘기고 계속 도는 안쪽 오류(엔티티·블록 엔티티 틱 실패, 저장 실패)를 로그에 남긴 직후에 불린다. 취소할 수 없다.
// 틱 오류는 그 region 스레드에서(isAsync()==false), 저장 오류는 파일 스레드에서(isAsync()==true) 불린다.
package org.domi.furnace.api.event.server;

import java.util.Objects;
import org.domi.furnace.api.event.Event;

public final class ServerInternalErrorEvent extends Event {

    private final String message;
    private final Throwable error;

    public ServerInternalErrorEvent(String message, Throwable error, boolean async) {
        super(async);
        this.message = Objects.requireNonNull(message, "message");
        this.error = Objects.requireNonNull(error, "error");
    }

    /** 무엇을 하다 났는지(영어). */
    public String message() { return message; }

    /** 난 오류. */
    public Throwable error() { return error; }
}
