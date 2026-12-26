// 접속 검사(PlayerAdmitEvent 까지)가 끝나고 로그인 성공 패킷을 보내기 직전에 불린다. 1.20.1 에는 구성 단계가 없어 로그인 단계의 마지막 자리를 쓴다.
// 비동기 스레드(접속 이벤트 전용 "User Authenticator #N")에서 불린다.
// 모든 처리기가 돌아올 때까지 로그인이 멈춰 있으므로 플레이어 데이터를 미리 읽는 등의 블로킹 작업을 해도 된다.
// 로그인 단계에는 keep-alive 가 없으므로 로그인 시간 제한(30초) 안에 돌아와야 한다. 연결 정보로만 판단한다.
// 거부하면 로그인 끊기 패킷으로 끊는다. 접속마다 한 번 불린다.
package org.domi.furnace.api.event.player;

import java.util.Objects;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.net.PlayerConnection;
import org.domi.furnace.api.text.Text;

public final class AsyncPlayerConfigureEvent extends Event {

    private final PlayerConnection connection;
    private boolean allowed = true;
    private Text kickMessage = Text.empty();

    public AsyncPlayerConfigureEvent(PlayerConnection connection) {
        super(true);   // 접속 이벤트 전용 플랫폼 스레드에서 불린다
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    public PlayerConnection connection() { return connection; }

    public boolean isAllowed() { return allowed; }

    public Text kickMessage() { return kickMessage; }

    public void allow() {
        allowed = true;
        kickMessage = Text.empty();
    }

    public void disallow(Text message) {
        allowed = false;
        kickMessage = Objects.requireNonNull(message, "message");
    }
}
