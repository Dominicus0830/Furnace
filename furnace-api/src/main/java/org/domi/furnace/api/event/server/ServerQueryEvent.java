// GameSpy4 질의(enable-query)에 답하기 직전에 불린다. 처리기는 답에 실을 값을 바꿀 수 있다. 전체 정보(FULL) 답은 5초 동안 다시 쓰이므로 그 사이의 질의에는 불리지 않는다.
// 비동기 이벤트다(질의 전용 스레드). 오래 걸리면 그동안 다른 질의가 답을 못 받는다.
package org.domi.furnace.api.event.server;

import java.net.InetAddress;
import java.util.List;
import org.domi.furnace.api.event.Event;

public final class ServerQueryEvent extends Event {

    /** BASIC: 짧은 상태. FULL: 플러그인과 접속자 이름까지. */
    public enum Type { BASIC, FULL }

    /** 답에 실리는 플러그인 하나. version 은 null 일 수 있다. */
    public record PluginInfo(String name, String version) {}

    private final Type type;
    private final InetAddress address;
    private String motd;
    private String map;
    private int currentPlayers;
    private int maxPlayers;
    private int port;
    private String hostname;
    private String gameVersion;
    private String serverVersion;
    private List<PluginInfo> plugins;
    private List<String> players;

    public ServerQueryEvent(Type type, InetAddress address, String motd, String map, int currentPlayers, int maxPlayers, int port, String hostname,
                            String gameVersion, String serverVersion, List<PluginInfo> plugins, List<String> players) {
        super(true);
        this.type = type;
        this.address = address;
        this.motd = motd;
        this.map = map;
        this.currentPlayers = currentPlayers;
        this.maxPlayers = maxPlayers;
        this.port = port;
        this.hostname = hostname;
        this.gameVersion = gameVersion;
        this.serverVersion = serverVersion;
        this.plugins = List.copyOf(plugins);
        this.players = List.copyOf(players);
    }

    public Type type() { return type; }

    /** 물어본 쪽의 주소. */
    public InetAddress address() { return address; }

    public String motd() { return motd; }

    public void motd(String motd) { this.motd = motd; }

    /** 월드 이름 칸. */
    public String map() { return map; }

    public void map(String map) { this.map = map; }

    public int currentPlayers() { return currentPlayers; }

    public void currentPlayers(int currentPlayers) { this.currentPlayers = currentPlayers; }

    public int maxPlayers() { return maxPlayers; }

    public void maxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }

    /** 게임 포트(질의 포트가 아니다). */
    public int port() { return port; }

    public void port(int port) { this.port = port; }

    /** 서버 주소 칸. */
    public String hostname() { return hostname; }

    public void hostname(String hostname) { this.hostname = hostname; }

    /** 마인크래프트 버전. BASIC 답에는 실리지 않는다. */
    public String gameVersion() { return gameVersion; }

    public void gameVersion(String gameVersion) { this.gameVersion = gameVersion; }

    /** 서버 소프트웨어 이름과 버전. FULL 답의 plugins 칸 앞머리다. */
    public String serverVersion() { return serverVersion; }

    public void serverVersion(String serverVersion) { this.serverVersion = serverVersion; }

    /** FULL 답에 실을 플러그인(BASIC 이면 비어 있다). */
    public List<PluginInfo> plugins() { return plugins; }

    public void plugins(List<PluginInfo> plugins) { this.plugins = List.copyOf(plugins); }

    /** FULL 답에 실을 접속자 이름(BASIC 이면 비어 있다). */
    public List<String> players() { return players; }

    public void players(List<String> players) { this.players = List.copyOf(players); }
}
