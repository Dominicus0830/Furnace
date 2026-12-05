package org.domi.furnace.compat.nms.port;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.domi.furnace.compat.nms.port.gen.ServerCommandsStatsPorts;
import org.junit.jupiter.api.Test;

/** 이식 줄(영역 8) 순수 정적 호출 — 바닐라 식과 같은 값: 채팅 글자 검사, 청크 추적 거리. */
class PortBridgeServerCommandsStatsTest {

    @Test
    void chatCharactersMatchVanilla() {
        assertEquals(false, ServerCommandsStatsPorts.ServerGamePacketListenerImpl$isChatMessageIllegal("hello"));
        assertEquals(true, ServerCommandsStatsPorts.ServerGamePacketListenerImpl$isChatMessageIllegal("a§b"));
        assertEquals(true, ServerCommandsStatsPorts.ServerGamePacketListenerImpl$isChatMessageIllegal("a\nb"));
        assertEquals(true, ServerCommandsStatsPorts.ServerGamePacketListenerImpl$isChatMessageIllegal("a\u007fb"));
        assertEquals(false, ServerCommandsStatsPorts.ServerGamePacketListenerImpl$isChatMessageIllegal(""));
        assertEquals(false, ServerCommandsStatsPorts.ServerGamePacketListenerImpl$isChatMessageIllegal("한글 ok ~"));
    }

    @Test
    void viewDistanceMatchesVanillaFormula() {
        // 바닐라 isWithinDistance(…, false): 둘레 한 겹 뺀 안쪽
        for (int d = 0; d < 12; d++) {
            for (int x = -14; x <= 14; x++) {
                for (int z = -14; z <= 14; z++) {
                    int dx = Math.max(0, Math.abs(x) - 1), dz = Math.max(0, Math.abs(z) - 1);
                    long major = Math.max(0, Math.max(dx, dz)), minor = Math.min(dx, dz);
                    boolean expect = minor * minor + major * major < (long) (d * d);
                    assertEquals(expect, ServerCommandsStatsPorts.ChunkTrackingView$isInViewDistance(0, 0, d, x, z), d + " " + x + "," + z);
                }
            }
        }
    }
}
