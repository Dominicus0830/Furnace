// 바닐라 접속 검사(밴, 화이트리스트, 인원)가 끝나고 플레이어 객체가 처음 생긴 때 전역 스레드에서 불린다. 압축 설정·로그인 성공 패킷 전이라 아직 로그인 단계다.
// 처음 값은 검사 결과(PlayerLoginEvent 구독자가 바꿨으면 그 값)이고, 이 이벤트의 결과가 접속을 정한다. 권한이나 이름을 보고 만석인 서버에 들여보내는 자리다.
// 여기서 받은 Player 는 구성 단계를 지나 월드에 들어갈 때까지 같은 객체다. 다만 저장 데이터는 아직 읽지 않았고(인벤토리·위치가 비어 있다) 접속자 목록에도 없다.
// 여기서 보낸 메시지는 월드에 들어갈 때 나간다. 구독자가 있으면 같은 계정의 옛 접속을 먼저 내보낸 뒤 부른다(Paper 와 같다).
// 이 뒤 월드에 들어오기 전에 끊기면 PlayerQuitEvent 는 없고 PlayerConnectionCloseEvent 만 온다.
// 구성 단계로 되돌아갔다가 다시 들어오는 플레이어는 새 객체라, 월드에 들어가기 직전에 한 번 더 불린다.
package org.domi.furnace.api.event.player;

import java.util.Objects;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.net.PlayerConnection;
import org.domi.furnace.api.text.Text;

public final class PlayerAdmitEvent extends PlayerEvent {

    private final PlayerConnection connection;
    private PlayerLoginEvent.Result result;
    private Text kickMessage;

    public PlayerAdmitEvent(Player player, PlayerConnection connection, PlayerLoginEvent.Result result, Text kickMessage) {
        super(player);
        this.connection = connection;
        this.result = Objects.requireNonNull(result, "result");
        this.kickMessage = kickMessage == null ? Text.empty() : kickMessage;
    }

    public PlayerConnection connection() { return connection; }

    public PlayerLoginEvent.Result result() { return result; }

    public boolean isAllowed() { return result == PlayerLoginEvent.Result.ALLOWED; }

    /** 거부 사유(허용이면 빈 문자). */
    public Text kickMessage() { return kickMessage; }

    public void allow() {
        result = PlayerLoginEvent.Result.ALLOWED;
        kickMessage = Text.empty();
    }

    public void disallow(PlayerLoginEvent.Result result, Text message) {
        this.result = Objects.requireNonNull(result, "result");
        this.kickMessage = Objects.requireNonNull(message, "message");
    }
}
