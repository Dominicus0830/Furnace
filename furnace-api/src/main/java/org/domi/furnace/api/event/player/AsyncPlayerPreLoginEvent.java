// 인증이 끝난 뒤 접속을 받기 전에 불린다. 블로킹 작업(DB 조회 등)을 해도 되는 비동기 스레드에서 불린다. 거부하면 사유와 함께 끊는다.
package org.domi.furnace.api.event.player;

import java.net.InetAddress;
import java.util.UUID;
import org.domi.furnace.api.entity.ProfileData;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.net.PlayerConnection;
import org.domi.furnace.api.text.Text;

public final class AsyncPlayerPreLoginEvent extends Event {

    public enum Result { ALLOWED, KICK_FULL, KICK_BANNED, KICK_WHITELIST, KICK_OTHER }

    private final String name;
    private final UUID uniqueId;
    private final InetAddress address;
    private Result result = Result.ALLOWED;
    private Text kickMessage = Text.empty();
    private final PlayerConnection connection;
    private ProfileData profile;

    public AsyncPlayerPreLoginEvent(String name, UUID uniqueId, InetAddress address) {
        this(name, uniqueId, address, null);
    }

    public AsyncPlayerPreLoginEvent(String name, UUID uniqueId, InetAddress address, PlayerConnection connection) {
        this(new ProfileData(uniqueId, name), address, connection);
    }

    public AsyncPlayerPreLoginEvent(ProfileData profile, InetAddress address, PlayerConnection connection) {
        super(true);   // 접속 이벤트 전용 스레드 "User Authenticator #N" 에서 불린다(Paper 와 같은 이름, isAsynchronous()=true)
        this.name = profile.name();
        this.uniqueId = profile.id();
        this.profile = profile;
        this.address = address;
        this.connection = connection;
    }

    /** 이 접속의 연결(핸드셰이크 정보·연결 번호). 서버가 부를 때는 null 이 아니다. */
    public PlayerConnection connection() { return connection; }

    public String name() { return name; }

    public UUID uniqueId() { return uniqueId; }

    public InetAddress address() { return address; }

    /** 이 접속이 쓸 프로필(UUID, 이름, 스킨 속성). 처음 값은 인증 서버나 프록시가 준 것이다. */
    public ProfileData profile() { return profile; }

    /** 프로필을 바꾼다. 화이트리스트·밴 검사부터 월드에 들어간 뒤까지 모두 이 프로필을 쓴다. {@link #name()}·{@link #uniqueId()} 는 처음 값 그대로다. */
    public void profile(ProfileData profile) { this.profile = java.util.Objects.requireNonNull(profile, "profile"); }

    public Result result() { return result; }

    public Text kickMessage() { return kickMessage; }

    public void allow() {
        result = Result.ALLOWED;
        kickMessage = Text.empty();
    }

    public void disallow(Result result, Text message) {
        this.result = result;
        this.kickMessage = message;
    }
}
