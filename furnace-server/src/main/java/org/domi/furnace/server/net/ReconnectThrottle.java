package org.domi.furnace.server.net;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;

/**
 * Paper {@code ServerHandshakePacketListenerImpl} 의 재접속 제한: 같은 주소가 {@code millis} 안에 다시 로그인을 시작하면 거절하고,
 * 거절된 시도도 시각을 새로 찍는다. {@code 127.0.0.1} 은 건너뛴다. 200번마다 지난 항목을 지운다.
 */
public final class ReconnectThrottle {

    public static final String KICK = "Connection throttled! Please wait before reconnecting.";

    private final Map<InetAddress, Long> seen = new HashMap<>();
    private int counter;

    /** 거절해야 하면 true. millis 가 0 이하면 끔. */
    synchronized boolean tooSoon(InetAddress address, long now, long millis) {
        if (millis <= 0 || address == null) return false;
        Long last = seen.get(address);
        if (last != null && !"127.0.0.1".equals(address.getHostAddress()) && now - last < millis) {
            seen.put(address, now);
            return true;
        }
        seen.put(address, now);
        if (++counter > 200) {
            counter = 0;
            seen.values().removeIf(at -> now - at > millis);
        }
        return false;
    }
}
