package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.UUID;
import java.time.Instant;
import java.util.List;
import net.minecraft.network.chat.LastSeenMessages;
import net.minecraft.network.chat.SignedMessageBody;
import net.minecraft.network.chat.SignedMessageLink;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.port.gen.NetworkPorts;
import org.junit.jupiter.api.Test;

/**
 * 이식 다리 V1(값 레코드 복사) 첫 줄 — 채팅 서명 사슬 고리(SignedMessageLink). 호환 스텁이 NMS 레코드를 중립 복사본으로 바꿔 서버 레코드의 같은 메서드를 부르고,
 * 결과를 NMS 레코드로 되돌린 값이 바닐라 식(root=0번, unsigned=nil 세션, advance=+1·MAX 면 null)과 같은가.
 */
class PortBridgeNetworkTest {

    static final UUID A = new UUID(1L, 2L), B = new UUID(3L, 4L);

    @Test
    void rootAndUnsignedMatchVanilla() {
        assertEquals(new SignedMessageLink(0, A, B), NetworkPorts.SignedMessageLink$root(A, B));
        assertEquals(new SignedMessageLink(0, A, new UUID(0L, 0L)), NetworkPorts.SignedMessageLink$unsigned(A));
    }

    @Test
    void advanceCountsUpAndStopsAtMax() {
        assertEquals(new SignedMessageLink(8, A, B), NetworkPorts.SignedMessageLink$advance(new SignedMessageLink(7, A, B)));
        assertEquals(new SignedMessageLink(Integer.MAX_VALUE, A, B), NetworkPorts.SignedMessageLink$advance(new SignedMessageLink(Integer.MAX_VALUE - 1, A, B)));
        assertNull(NetworkPorts.SignedMessageLink$advance(new SignedMessageLink(Integer.MAX_VALUE, A, B)));
    }

    @Test
    void wrongReceiverTypeIsRefusedHonestly() {
        assertThrows(UnsupportedNmsCall.class, () -> NetworkPorts.SignedMessageLink$advance("not a link"));
    }

    @Test
    void unsignedBodyMatchesVanilla() {
        Instant before = Instant.now();
        SignedMessageBody b = NetworkPorts.SignedMessageBody$unsigned("hello");
        Instant after = Instant.now();
        assertEquals("hello", b.content());
        assertEquals(0L, b.salt());
        assertEquals(new LastSeenMessages(List.of()), b.lastSeen());
        assertEquals(true, !b.timeStamp().isBefore(before) && !b.timeStamp().isAfter(after), "timestamp is the call time");
    }
}
