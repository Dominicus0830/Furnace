// 서버 목록(멀티플레이 화면)이 상태를 물을 때 네트워크 스레드에서 불린다. 월드 상태를 직접 보지 않는다. 응답의 MOTD 와 인원을 바꿀 수 있다.
package org.domi.furnace.api.event.server;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.text.Text;

public final class ServerListPingEvent extends Event implements Cancellable {

    /** 응답 sample 의 접속자 한 줄. */
    public record Sample(String name, UUID id) {}

    private final InetAddress address;
    private Text motd;
    private int numPlayers;
    private int maxPlayers;
    private boolean hidePlayers;
    private final String hostname;
    private final int hostPort;
    private final int clientProtocol;
    private String versionName;
    private int protocol;
    private final List<Sample> sample;
    private boolean cancelled;

    /** 서버 목록 응답 전체를 보는 생성자(Paper PaperServerListPingEvent 가 보는 값). */
    public ServerListPingEvent(InetAddress address, String hostname, int hostPort, int clientProtocol, Text motd, int numPlayers, int maxPlayers,
                               boolean hidePlayers, String versionName, int protocol, List<Sample> sample) {
        this.address = address;
        this.hostname = hostname;
        this.hostPort = hostPort;
        this.clientProtocol = clientProtocol;
        this.motd = motd;
        this.numPlayers = numPlayers;
        this.maxPlayers = maxPlayers;
        this.hidePlayers = hidePlayers;
        this.versionName = versionName;
        this.protocol = protocol;
        this.sample = new ArrayList<>(sample);
    }

    public ServerListPingEvent(InetAddress address, Text motd, int numPlayers, int maxPlayers, boolean hidePlayers) {
        this.address = address;
        this.motd = motd;
        this.numPlayers = numPlayers;
        this.maxPlayers = maxPlayers;
        this.hidePlayers = hidePlayers;
        this.hostname = null;
        this.hostPort = 0;
        this.clientProtocol = -1;
        this.versionName = null;
        this.protocol = -1;
        this.sample = new ArrayList<>();
    }

    /** 묻는 쪽 주소(모르면 null). */
    public InetAddress address() { return address; }

    public Text motd() { return motd; }

    public void setMotd(Text motd) { this.motd = Objects.requireNonNull(motd, "motd"); }

    /** 보일 접속자 수. */
    public int numPlayers() { return numPlayers; }

    public void setNumPlayers(int numPlayers) { this.numPlayers = numPlayers; }

    public int maxPlayers() { return maxPlayers; }

    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }

    /** true 면 접속자 이름 목록(sample)을 보내지 않는다. */
    public boolean hidePlayers() { return hidePlayers; }

    public void setHidePlayers(boolean hidePlayers) { this.hidePlayers = hidePlayers; }

    /** 클라이언트가 핸드셰이크에 적은 접속 주소(모르면 null). */
    public String hostname() { return hostname; }

    public int hostPort() { return hostPort; }

    /** 클라이언트가 보낸 프로토콜 번호(모르면 -1). */
    public int clientProtocol() { return clientProtocol; }

    /** 응답의 version.name (null 이면 서버 기본). */
    public String versionName() { return versionName; }

    public void setVersionName(String versionName) { this.versionName = versionName; }

    /** 응답의 version.protocol (-1 이면 서버 기본). */
    public int protocol() { return protocol; }

    public void setProtocol(int protocol) { this.protocol = protocol; }

    /** 응답에 실릴 접속자 sample — 처리기가 고칠 수 있다. */
    public List<Sample> sample() { return sample; }

    /** 취소하면 응답을 보내지 않고 연결을 닫는다. */
    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
