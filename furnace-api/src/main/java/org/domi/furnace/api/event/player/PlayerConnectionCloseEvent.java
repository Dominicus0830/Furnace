// 인증을 마친 연결이 닫히면 불린다(Paper PlayerConnectionCloseEvent). 로그인·구성 단계에서 끊겨
// 플레이어 객체가 한 번도 생기지 않은 접속도 여기로 온다. 월드에 들어왔던 플레이어는 PlayerQuitEvent 뒤에 불린다.
// 불리는 스레드: 월드에 들어왔던 플레이어면 전역 스레드, 그 전에 끊긴 연결이면 연결 스레드 — 월드·플레이어를 만지지 않는다. AsyncPlayerPreLoginEvent 에서 잡아 둔 자원을 여기서 푼다.
package org.domi.furnace.api.event.player;

import java.net.InetAddress;
import java.util.UUID;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.net.ConnectionPhase;
import org.domi.furnace.api.net.QuitReason;

public final class PlayerConnectionCloseEvent extends Event {

    private final String name;
    private final UUID uniqueId;
    private final InetAddress address;
    private final ConnectionPhase phase;
    private final boolean joined;
    private final QuitReason reason;

    public PlayerConnectionCloseEvent(String name, UUID uniqueId, InetAddress address, ConnectionPhase phase, boolean joined, QuitReason reason) {
        this.name = name;
        this.uniqueId = uniqueId;
        this.address = address;
        this.phase = phase;
        this.joined = joined;
        this.reason = reason;
    }

    public String name() { return name; }

    public UUID uniqueId() { return uniqueId; }

    /** 접속 주소. 알 수 없으면 null. */
    public InetAddress address() { return address; }

    /** 끊긴 순간의 단계(LOGIN·CONFIGURATION·PLAY). */
    public ConnectionPhase phase() { return phase; }

    /** 월드에 플레이어로 들어왔었나. false 면 PlayerQuitEvent 가 없었다. */
    public boolean joined() { return joined; }

    public QuitReason reason() { return reason; }
}
