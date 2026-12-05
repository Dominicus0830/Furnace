package org.domi.furnace.server.net;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetAddress;
import org.junit.jupiter.api.Test;

/** Guava InetAddresses.toAddrString 과 같은 글(문서 예). */
class InetTextTest {
    @Test
    void v4AndV6() throws Exception {
        assertEquals("127.0.0.1", InetText.toAddrString(InetAddress.getByName("127.0.0.1")));
        assertEquals("::1", InetText.toAddrString(InetAddress.getByName("::1")));
        assertEquals("::", InetText.toAddrString(InetAddress.getByName("::")));
        assertEquals("2001:db8::1", InetText.toAddrString(InetAddress.getByName("2001:0db8:0:0:0:0:0:1")));
        assertEquals("1:0:0:2::3", InetText.toAddrString(InetAddress.getByName("1:0:0:2:0:0:0:3")));
        assertEquals("fe80::1", InetText.toAddrString(InetAddress.getByName("fe80::1")));
    }
}
