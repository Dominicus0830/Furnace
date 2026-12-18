// 시험용: ServerLoginContext 의 패키지 전용 상태 JSON 을 다른 패키지 시험에서 부른다.
package org.domi.furnace.server.net;

import java.util.List;

public final class ServerLoginContextAccess {
    private ServerLoginContextAccess() {}

    public static ServerLoginContext offline(String motd) { return ServerLoginContext.offline(motd); }

    public static String statusJson(ServerLoginContext ctx, org.domi.furnace.server.plugin.GameEvents events) {
        return ctx.statusJson(List.of(), List.of(), events, (java.net.InetAddress) null);
    }

    /** 핸드셰이크 값을 이벤트에 보이는 길(취소하면 null). */
    public static String statusJson(ServerLoginContext ctx, org.domi.furnace.server.plugin.GameEvents events, String hostname, int port, int protocol,
                                    List<org.domi.furnace.server.players.GameProfile> online) {
        return ctx.statusJson(online, online.stream().map(g -> true).toList(), events,
                new org.domi.furnace.server.plugin.GameEvents.StatusRequest(null, hostname, port, protocol));
    }
}
