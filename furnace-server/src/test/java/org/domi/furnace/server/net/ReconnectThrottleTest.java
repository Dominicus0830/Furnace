package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetAddress;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/** Paper 재접속 제한: 같은 주소의 잦은 접속은 거절하고 거절도 시각을 새로 찍는다. 127.0.0.1 과 꺼짐(0·-1)은 통과. */
class ReconnectThrottleTest {

    @Test
    void sameAddressIsThrottled() throws Exception {
        var t = new ReconnectThrottle();
        var a = InetAddress.getByName("10.0.0.1");
        assertFalse(t.tooSoon(a, 1000, 4000));
        assertTrue(t.tooSoon(a, 3000, 4000));
        assertTrue(t.tooSoon(a, 6000, 4000), "거절된 시도도 시각을 새로 찍는다");
        assertFalse(t.tooSoon(a, 10_000, 4000));
        assertFalse(t.tooSoon(InetAddress.getByName("10.0.0.2"), 10_001, 4000));
    }

    @Test
    void localhostAndDisabledPass() throws Exception {
        var t = new ReconnectThrottle();
        var local = InetAddress.getByName("127.0.0.1");
        assertFalse(t.tooSoon(local, 0, 4000));
        assertFalse(t.tooSoon(local, 1, 4000));
        var a = InetAddress.getByName("10.0.0.1");
        assertFalse(t.tooSoon(a, 0, 0));
        assertFalse(t.tooSoon(a, 1, -1));
    }

    @Test
    void configKey() {
        var p = new Properties();
        assertTrue(ConnectionLimits.fromProperties(p, m -> {}).reconnectThrottle() == 4000);
        p.setProperty("connection.throttle-millis", "-1");
        assertTrue(ConnectionLimits.fromProperties(p, m -> {}).reconnectThrottle() == -1);
    }

    /** 기동 때는 server.properties rate-limit 을 넣은 사본을 쓴다 — 사본에서도 설정한 값이 남아야 한다. */
    @Test
    void copyKeepsThrottle() {
        var p = new Properties();
        for (String v : new String[] {"-1", "0", "10000"}) {
            p.setProperty("connection.throttle-millis", v);
            var copy = ConnectionLimits.fromProperties(p, m -> {}).withVanillaRateLimit(0);
            assertEquals(Integer.parseInt(v), copy.reconnectThrottle());
        }
    }
}
