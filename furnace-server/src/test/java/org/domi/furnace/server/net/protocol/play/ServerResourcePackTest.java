// 리소스 팩 보내기 패킷(resource_pack)의 와이어 바이트와 응답 규칙(바닐라 ServerboundResourcePackPacket.Action 네 가지)
package org.domi.furnace.server.net.protocol.play;

import static org.junit.jupiter.api.Assertions.*;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import org.domi.furnace.api.text.Text;
import org.domi.furnace.server.net.ResourcePackResponses;
import org.domi.furnace.server.net.protocol.PacketIds;
import org.junit.jupiter.api.Test;

class ServerResourcePackTest {

    private static String hex(ServerResourcePack p) {
        ByteBuf b = Unpooled.buffer();
        p.write(b);
        String h = ByteBufUtil.hexDump(b);
        b.release();
        return h;
    }

    @Test
    void withoutPrompt() {
        ServerResourcePack p = new ServerResourcePack("u", "", true, null);
        assertEquals(PacketIds.PLAY_CLIENTBOUND_RESOURCE_PACK, p.id());
        assertEquals("0175" + "00" + "01" + "00", hex(p), "주소, 해시, 필수, 안내 없음");
    }

    @Test
    void withPrompt_isJsonString() {
        // {"text":"hi"} = 13글자
        assertEquals("0175" + "026162" + "00" + "01" + "0d" + ByteBufUtil.hexDump("{\"text\":\"hi\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                hex(new ServerResourcePack("u", "ab", false, Text.text("hi"))));
    }

    @Test
    void hashTooLongRejected() {
        assertThrows(IllegalArgumentException.class, () -> new ServerResourcePack("u", "x".repeat(41), false, null));
    }

    @Test
    void responseStatus() {
        assertTrue(ResourcePackResponses.isTerminal(0));    // SUCCESSFULLY_LOADED
        assertTrue(ResourcePackResponses.isTerminal(1));    // DECLINED
        assertTrue(ResourcePackResponses.isTerminal(2));    // FAILED_DOWNLOAD
        assertFalse(ResourcePackResponses.isTerminal(3));   // ACCEPTED
        assertEquals(4, ResourcePackResponses.ACTION_COUNT);
        assertTrue(ResourcePackResponses.kicksRequired(1, true));
        assertFalse(ResourcePackResponses.kicksRequired(1, false));
        assertFalse(ResourcePackResponses.kicksRequired(2, true));
    }
}
